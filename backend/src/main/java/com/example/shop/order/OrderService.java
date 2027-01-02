package com.example.shop.order;

import com.example.shop.ShopSettings;
import com.example.shop.cart.CartService;
import com.example.shop.common.ResourceNotFoundException;
import com.example.shop.notify.TrackingLinks;
import com.example.shop.notify.TrackingProperties;
import com.example.shop.order.OrderDtos.*;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional
public class OrderService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";   // no 0/O/1/I

    private final JdbcClient jdbc;
    private final CartService carts;
    private final ShopSettings shop;
    private final JsonMapper json;
    private final String secret;
    private final TrackingProperties tracking;
    private final int returnWindowDays;

    public OrderService(JdbcClient jdbc, CartService carts, ShopSettings shop, JsonMapper json,
                        TrackingProperties tracking,
                        @Value("${app.order-secret}") String secret,
                        @Value("${app.return-window-days:3}") int returnWindowDays) {
        this.tracking = tracking;
        this.returnWindowDays = returnWindowDays;
        this.secret = secret;
        this.jdbc = jdbc;
        this.carts = carts;
        this.shop = shop;
        this.json = json;
    }

    // ---------- what the checkout page shows ----------

    @Transactional(readOnly = true)
    public Options options(long cartId, DeliveryType delivery) {
        var q = carts.quote(cartId, false);
        if (q.lines().isEmpty()) throw bad("Your cart is empty");
        var totals = totals(q, delivery);
        return new Options(totals, cod(totals, delivery), shop.allowedStates(), shop.pickup().address());
    }

    private OrderPricing.Totals totals(CartService.Quote q, DeliveryType delivery) {
        return OrderPricing.totals(q.subtotal(), q.discount(), delivery, shop.freeShippingAbove(), shop.shippingFee());
    }

    private OrderPricing.CodOffer cod(OrderPricing.Totals t, DeliveryType delivery) {
        var c = shop.cod();
        return OrderPricing.codOffer(t.total(), delivery, c.enabled(), c.minPrepaidPercent(), c.maxOrder());
    }

    // ---------- placing the order ----------

    /** A repeated request with the same idempotency key returns the order it already created. */
    public OrderView place(Long cartId, Long userId, String idempotencyKey, PlaceRequest r) {
        // R-15: every order is paid by UPI, so with no UPI ID set up the customer could not pay and the order would only expire
        if (shop.upiId() == null || shop.upiId().isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The shop is not taking orders right now. Please try again later.");
        }
        String fingerprint = fingerprint(r);
        if (idempotencyKey != null) {
            var stored = jdbc.sql("select idem_fingerprint from orders where idempotency_key = :k").param("k", idempotencyKey)
                    .query((rs, i) -> java.util.Optional.ofNullable(rs.getString(1))).optional();
            if (stored.isPresent()) {
                // R-10: the same key is only a retry when the request is the same and the cart is already used up by that order
                boolean sameRequest = stored.get().map(fingerprint::equals).orElse(true);
                boolean cartFilledAgain = cartId != null && !carts.quote(cartId, false).lines().isEmpty();
                if (!sameRequest || cartFilledAgain) {
                    throw conflict("This checkout was already used. Please review your cart and place the order again.");
                }
                var existing = existing(idempotencyKey);
                if (existing.isPresent()) return existing.get();
            }
        }
        if (cartId == null) throw bad("Your cart is empty");
        var q = carts.quote(cartId, true);                 // locks the coupon row while we count its uses
        if (q.lines().isEmpty()) throw bad("Your cart is empty");
        for (var l : q.lines()) {
            if (l.issue() != null) throw conflict(l.title() + ": " + l.issue() + ". Update your cart and try again.");
        }
        boolean courier = r.delivery() == DeliveryType.COURIER;
        if (courier) checkAddress(r.address());

        var totals = totals(q, r.delivery());
        if (totals.total().compareTo(r.expectedTotal()) != 0) {
            throw conflict("Prices changed. Please review your order and try again.");
        }
        var payNow = totals.total();
        var onDelivery = BigDecimal.ZERO;
        if (r.payment() == PaymentMode.PARTIAL_COD) {
            var offer = cod(totals, r.delivery());
            if (!offer.available()) throw bad("Cash on delivery is not available for this order");
            payNow = offer.payNow();
            onDelivery = offer.payOnDelivery();
        }
        if (q.couponId() != null) checkCustomerLimit(q.couponId(), userId, r.contact().email());

        // Take the stock first. The condition makes it impossible to sell more than we have.
        for (var l : q.lines()) {
            int changed = jdbc.sql("update variant set stock = stock - :q where id = :v and stock >= :q")
                    .param("q", l.quantity()).param("v", l.variantId()).update();
            if (changed == 0) throw conflict(l.title() + " just sold out. Please update your cart.");
        }

        String orderNo = "SH-" + random(8);
        String pickupCode = courier ? null : random(6);
        long orderId = jdbc.sql("""
                insert into orders(order_no, user_id, contact_name, contact_email, contact_phone, delivery_type,
                                   shipping_address, coupon_id, subtotal, discount, shipping_fee, total, cod_amount, pickup_code, idempotency_key, idem_fingerprint)
                values (:no, :u, :name, :email, :phone, :d, cast(:addr as jsonb), :cid, :sub, :disc, :ship, :total, :cod, :pc, :idem, :fp)
                returning id
                """)
                .param("no", orderNo).param("u", userId).param("name", r.contact().name().strip())
                .param("email", r.contact().email().strip().toLowerCase()).param("phone", r.contact().phone())
                .param("d", r.delivery().name()).param("addr", courier ? addressJson(r) : null)
                .param("cid", q.couponId()).param("sub", totals.subtotal()).param("disc", totals.discount())
                .param("ship", totals.shipping()).param("total", totals.total()).param("cod", onDelivery)
                .param("pc", pickupCode).param("idem", idempotencyKey).param("fp", fingerprint).query(Long.class).single();

        for (var l : q.lines()) {
            jdbc.sql("""
                    insert into order_item(order_id, variant_id, title, sku, mrp, unit_price, unit_cost, quantity)
                    select :o, v.id, p.title, v.sku, :mrp, :price, v.cost_price, :q
                    from variant v join product p on p.id = v.product_id where v.id = :v
                    """).param("o", orderId).param("v", l.variantId()).param("mrp", l.mrp())
                    .param("price", l.price()).param("q", l.quantity()).update();
            jdbc.sql("insert into stock_movement(variant_id, quantity, reason) values (:v, :q, 'SALE')")
                    .param("v", l.variantId()).param("q", -l.quantity()).update();
        }
        UpiService.createPayment(jdbc, orderId, payNow);
        carts.clear(cartId);
        var token = OrderTokens.sign(secret, orderNo);
        return view(orderNo, userId, token).orElseThrow().withToken(token);
    }

    /** A short hash of what the customer asked for, used to tell a real retry from a different checkout that reuses the key. */
    static String fingerprint(PlaceRequest r) {
        var a = r.address();
        var text = String.join("|", r.delivery().name(), r.payment().name(), r.expectedTotal().stripTrailingZeros().toPlainString(),
                r.contact().name().strip(), r.contact().email().strip().toLowerCase(), r.contact().phone(),
                a == null ? "" : String.join("~", a.line1(), String.valueOf(a.line2()), a.city(), a.state(), a.pinCode()));
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Transactional(readOnly = true)
    public java.util.Optional<OrderView> existing(String idempotencyKey) {
        return jdbc.sql("select order_no from orders where idempotency_key = :k").param("k", idempotencyKey)
                .query(String.class).optional().flatMap(no -> {
                    var token = OrderTokens.sign(secret, no);
                    return view(no, null, token).map(v -> v.withToken(token));
                });
    }

    private void checkAddress(Address a) {
        if (a == null) throw bad("Enter the delivery address");
        var allowed = shop.allowedStates();
        if (!allowed.isEmpty() && allowed.stream().noneMatch(s -> s.equalsIgnoreCase(a.state().strip()))) {
            throw bad("We currently deliver only in: " + String.join(", ", allowed) + ". Choose pickup or an address there.");
        }
    }

    private void checkCustomerLimit(long couponId, Long userId, String email) {
        int limit = jdbc.sql("select per_customer_limit from coupon where id = :id").param("id", couponId)
                .query(Integer.class).single();
        long used = jdbc.sql("""
                select count(*) from orders where coupon_id = :id and status <> 'CANCELLED'
                  and (user_id = :u or lower(contact_email) = lower(:e))
                """).param("id", couponId).param("u", userId).param("e", email.strip()).query(Long.class).single();
        if (used >= limit) throw bad("You have already used this coupon. Remove it to continue.");
    }

    private String addressJson(PlaceRequest r) {
        var a = r.address();
        var m = new LinkedHashMap<String, Object>();
        m.put("recipient", r.contact().name().strip());
        m.put("phone", r.contact().phone());
        m.put("line1", a.line1().strip());
        m.put("line2", a.line2() == null ? "" : a.line2().strip());
        m.put("city", a.city().strip());
        m.put("state", a.state().strip());
        m.put("pinCode", a.pinCode());
        return json.writeValueAsString(m);
    }

    private static String random(int n) {
        var sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        return sb.toString();
    }

    // ---------- reading an order ----------

    /** Visible to its owner (signed in) or to someone holding the signed link token. */
    @Transactional(readOnly = true)
    public java.util.Optional<OrderView> view(String orderNo, Long userId, String token) {
        var row = jdbc.sql("""
                select id, user_id, contact_email, contact_name, status, delivery_type, shipping_address::text as addr,
                       subtotal, discount, shipping_fee, total, cod_amount, pickup_code, created_at, delivered_at
                from orders where order_no = :n
                """).param("n", orderNo).query((rs, i) -> Map.<String, Object>ofEntries(
                Map.entry("id", rs.getLong("id")),
                Map.entry("owner", rs.getObject("user_id") == null ? -1L : rs.getLong("user_id")),
                Map.entry("email", rs.getString("contact_email")),
                Map.entry("name", rs.getString("contact_name")),
                Map.entry("status", rs.getString("status")),
                Map.entry("delivery", rs.getString("delivery_type")),
                Map.entry("addr", rs.getString("addr") == null ? "{}" : rs.getString("addr")),
                Map.entry("subtotal", rs.getBigDecimal("subtotal")),
                Map.entry("discount", rs.getBigDecimal("discount")),
                Map.entry("ship", rs.getBigDecimal("shipping_fee")),
                Map.entry("total", rs.getBigDecimal("total")),
                Map.entry("cod", rs.getBigDecimal("cod_amount")),
                Map.entry("pc", rs.getString("pickup_code") == null ? "" : rs.getString("pickup_code")),
                Map.entry("created", rs.getObject("created_at", OffsetDateTime.class)),
                Map.entry("deliveredAt", java.util.Optional.ofNullable(rs.getObject("delivered_at", OffsetDateTime.class))))).optional();
        if (row.isEmpty()) return java.util.Optional.empty();
        var o = row.get();
        boolean owner = userId != null && userId.equals(o.get("owner"));
        boolean hasToken = OrderTokens.matches(secret, orderNo, token);
        if (!owner && !hasToken) return java.util.Optional.empty();

        var items = jdbc.sql("""
                select i.id, i.title, i.sku, i.unit_price, i.mrp, i.quantity,
                       i.quantity - coalesce((select sum(r.quantity) from return_request r
                                               where r.order_item_id = i.id and r.status <> 'REJECTED'), 0) as returnable
                  from order_item i where i.order_id = :id order by i.id
                """).param("id", o.get("id")).query((rs, i) -> new Item(rs.getLong("id"), rs.getString("title"), rs.getString("sku"),
                        rs.getBigDecimal("unit_price"), rs.getBigDecimal("mrp"), rs.getInt("quantity"), rs.getInt("returnable"))).list();
        var ship = jdbc.sql("select courier, tracking_no from shipment where order_id = :id order by id desc limit 1")
                .param("id", o.get("id")).query((rs, i) -> new String[] {rs.getString(1), rs.getString(2)}).optional().orElse(null);
        var returns = jdbc.sql("""
                select i.title, r.quantity, r.reason, r.status, r.admin_note, r.created_at
                  from return_request r join order_item i on i.id = r.order_item_id
                 where i.order_id = :id order by r.id
                """).param("id", o.get("id")).query((rs, i) -> new ReturnInfo(rs.getString(1), rs.getInt(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getObject(6, OffsetDateTime.class))).list();
        var status = (String) o.get("status");
        var delivery = DeliveryType.valueOf((String) o.get("delivery"));
        var total = (BigDecimal) o.get("total");
        var cod = (BigDecimal) o.get("cod");
        boolean showPickup = delivery == DeliveryType.PICKUP;
        @SuppressWarnings("unchecked")
        var deliveredAt = ((java.util.Optional<OffsetDateTime>) o.get("deliveredAt")).orElse(null);
        var deadline = deliveredAt == null ? null : deliveredAt.plusDays(returnWindowDays);
        boolean canReturn = status.equals("DELIVERED") && deadline != null && OffsetDateTime.now().isBefore(deadline)
                && items.stream().anyMatch(it -> it.returnable() > 0);
        boolean paid = !status.equals("PENDING_PAYMENT") && !status.equals("CANCELLED");
        return java.util.Optional.of(new OrderView(orderNo, status, delivery, (String) o.get("name"),
                json.readValue((String) o.get("addr"), new TypeReference<Map<String, Object>>() {}), items,
                (BigDecimal) o.get("subtotal"), (BigDecimal) o.get("discount"), (BigDecimal) o.get("ship"),
                total, total.subtract(cod), cod,
                showPickup && paid ? (String) o.get("pc") : null,
                showPickup ? shop.pickup().address() : null, (OffsetDateTime) o.get("created"),
                ship == null ? null : ship[0], ship == null ? null : ship[1],
                ship == null ? null : TrackingLinks.url(tracking.urls(), ship[0], ship[1]),
                canReturn, deadline, returns, null));
    }

    public OrderView require(String orderNo, Long userId, String token) {
        return view(orderNo, userId, token).orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    public Long userId(String email) {
        return email == null ? null : jdbc.sql("select id from app_user where lower(email) = lower(:e)")
                .param("e", email).query(Long.class).optional().orElse(null);
    }

    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
    private static ResponseStatusException conflict(String m) { return new ResponseStatusException(HttpStatus.CONFLICT, m); }
}

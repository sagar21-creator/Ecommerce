package com.example.shop.cart;

import com.example.shop.cart.CartDtos.*;
import com.example.shop.common.ResourceNotFoundException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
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
public class CartService {
    static final int MAX_PER_ITEM = 10;

    private record Coupon(long id, String type, BigDecimal value, BigDecimal minOrder, BigDecimal maxDiscount,
                          OffsetDateTime startsAt, OffsetDateTime endsAt, Integer totalLimit) {}

    private record CouponResult(BigDecimal discount, String message, Long couponId) {
        CouponResult(BigDecimal discount, String message) { this(discount, message, null); }
    }

    /** The cart priced from current data. Used by checkout. */
    public record Quote(List<Line> lines, BigDecimal subtotal, BigDecimal discount, Long couponId, String couponCode) {}

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final BigDecimal freeShippingAbove;

    public CartService(JdbcClient jdbc, JsonMapper json,
                       @Value("${shop.free-shipping-above:1499}") BigDecimal freeShippingAbove) {
        this.jdbc = jdbc;
        this.json = json;
        this.freeShippingAbove = freeShippingAbove;
    }

    // ---------- finding the cart ----------

    /** Signed-in: the user's cart (a guest cart is merged into it). Guest: the cart for the cookie, or null. */
    public Long cartFor(String email, UUID token, boolean create) {
        if (email != null) return userCart(email, token);
        if (token == null) return null;
        if (create) {
            jdbc.sql("insert into cart(guest_token) values (:t) on conflict (guest_token) do nothing")
                    .param("t", token).update();
        }
        return jdbc.sql("select id from cart where guest_token = :t").param("t", token)
                .query(Long.class).optional().orElse(null);
    }

    private long userCart(String email, UUID token) {
        long userId = jdbc.sql("select id from app_user where lower(email) = lower(:e)").param("e", email)
                .query(Long.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        jdbc.sql("insert into cart(user_id) values (:u) on conflict (user_id) do nothing").param("u", userId).update();
        long cartId = jdbc.sql("select id from cart where user_id = :u").param("u", userId)
                .query(Long.class).single();
        if (token != null) mergeGuestCart(token, cartId);
        return cartId;
    }

    private void mergeGuestCart(UUID token, long target) {
        var guest = jdbc.sql("select id from cart where guest_token = :t and user_id is null").param("t", token)
                .query(Long.class).optional();
        if (guest.isEmpty()) return;
        long g = guest.get();
        jdbc.sql("""
                insert into cart_item(cart_id, variant_id, quantity)
                select cast(:target as bigint), variant_id, least(quantity, cast(:max as int))
                from cart_item where cart_id = :g
                on conflict (cart_id, variant_id) do update
                set quantity = least(cart_item.quantity + excluded.quantity, cast(:max as int))
                """).param("target", target).param("g", g).param("max", MAX_PER_ITEM).update();
        jdbc.sql("""
                update cart set updated_at = now(),
                  coupon_code = coalesce(coupon_code, (select coupon_code from cart where id = :g))
                where id = :target
                """).param("target", target).param("g", g).update();
        jdbc.sql("delete from cart where id = :g").param("g", g).update();
    }

    // ---------- changing the cart ----------

    public void add(long cartId, long variantId, int quantity) {
        int stock = availableStock(variantId);
        int existing = jdbc.sql("select quantity from cart_item where cart_id = :c and variant_id = :v")
                .param("c", cartId).param("v", variantId).query(Integer.class).optional().orElse(0);
        save(cartId, variantId, Math.min(Math.min(existing + quantity, MAX_PER_ITEM), stock));
    }

    public void setQuantity(long cartId, long variantId, int quantity) {
        if (quantity <= 0) {
            jdbc.sql("delete from cart_item where cart_id = :c and variant_id = :v")
                    .param("c", cartId).param("v", variantId).update();
            touch(cartId);
            return;
        }
        save(cartId, variantId, Math.min(Math.min(quantity, MAX_PER_ITEM), availableStock(variantId)));
    }

    private int availableStock(long variantId) {
        int stock = jdbc.sql("""
                select v.stock from variant v join product p on p.id = v.product_id
                where v.id = :v and v.active and p.status = 'ACTIVE'
                """).param("v", variantId).query(Integer.class).optional()
                .orElseThrow(() -> new ResourceNotFoundException("This product is not available"));
        if (stock <= 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "This item is out of stock");
        return stock;
    }

    private void save(long cartId, long variantId, int quantity) {
        jdbc.sql("""
                insert into cart_item(cart_id, variant_id, quantity) values (:c, :v, :q)
                on conflict (cart_id, variant_id) do update set quantity = excluded.quantity
                """).param("c", cartId).param("v", variantId).param("q", quantity).update();
        touch(cartId);
    }

    private void touch(long cartId) {
        jdbc.sql("update cart set updated_at = now() where id = :c").param("c", cartId).update();
    }

    // ---------- coupons ----------

    public void applyCoupon(long cartId, String code) {
        var clean = code.strip().toUpperCase(Locale.ROOT);
        var result = evaluate(clean, subtotal(lines(cartId)), false);
        if (result.message() != null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, result.message());
        jdbc.sql("update cart set coupon_code = :code, updated_at = now() where id = :c")
                .param("code", clean).param("c", cartId).update();
    }

    public void removeCoupon(long cartId) {
        jdbc.sql("update cart set coupon_code = null, updated_at = now() where id = :c").param("c", cartId).update();
    }

    /** The per-customer limit is checked when the order is placed, because guests have no account yet. */
    private CouponResult evaluate(String code, BigDecimal subtotal, boolean lock) {
        var found = jdbc.sql("""
                select id, type, value, min_order, max_discount, starts_at, ends_at, total_limit
                from coupon where code = :c
                """ + (lock ? " for update" : "")).param("c", code).query((rs, i) -> new Coupon(
                rs.getLong("id"), rs.getString("type"), rs.getBigDecimal("value"), rs.getBigDecimal("min_order"),
                rs.getBigDecimal("max_discount"), rs.getObject("starts_at", OffsetDateTime.class),
                rs.getObject("ends_at", OffsetDateTime.class), rs.getObject("total_limit", Integer.class))).optional();
        if (found.isEmpty()) return new CouponResult(BigDecimal.ZERO, "This coupon code is not valid");
        var c = found.get();
        var now = OffsetDateTime.now();
        if (now.isBefore(c.startsAt())) return new CouponResult(BigDecimal.ZERO, "This coupon is not active yet");
        if (now.isAfter(c.endsAt())) return new CouponResult(BigDecimal.ZERO, "This coupon has expired");
        if (subtotal.compareTo(c.minOrder()) < 0) {
            var more = c.minOrder().subtract(subtotal).setScale(0, RoundingMode.CEILING);
            return new CouponResult(BigDecimal.ZERO, "Add ₹" + more.toPlainString() + " more to use this coupon");
        }
        if (c.totalLimit() != null) {
            long used = jdbc.sql("select count(*) from orders where coupon_id = :id and status <> 'CANCELLED'")
                    .param("id", c.id()).query(Long.class).single();
            if (used >= c.totalLimit()) return new CouponResult(BigDecimal.ZERO, "This coupon has been fully used");
        }
        return new CouponResult(CouponMath.discount(c.type(), c.value(), c.maxDiscount(), subtotal), null, c.id());
    }

    public Quote quote(long cartId, boolean lockCoupon) {
        var lines = lines(cartId);
        var subtotal = subtotal(lines);
        var code = jdbc.sql("select coupon_code from cart where id = :c").param("c", cartId)
                .query(String.class).optional().orElse(null);
        if (code == null || subtotal.signum() == 0) return new Quote(lines, subtotal, BigDecimal.ZERO, null, null);
        var r = evaluate(code, subtotal, lockCoupon);
        if (r.message() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coupon " + code + ": " + r.message());
        }
        return new Quote(lines, subtotal, r.discount(), r.couponId(), code);
    }

    public void clear(long cartId) {
        jdbc.sql("delete from cart_item where cart_id = :c").param("c", cartId).update();
        removeCoupon(cartId);
    }

    // ---------- reading the cart ----------

    @Transactional(readOnly = true)
    public CartView view(long cartId) {
        var lines = lines(cartId);
        var subtotal = subtotal(lines);
        var code = jdbc.sql("select coupon_code from cart where id = :c").param("c", cartId)
                .query(String.class).optional().orElse(null);
        var discount = BigDecimal.ZERO;
        String message = null;
        if (code != null && subtotal.signum() > 0) {
            var r = evaluate(code, subtotal, false);
            discount = r.discount();
            message = r.message();
        }
        return build(lines, subtotal, discount, code, message);
    }

    public CartView emptyView() {
        return build(List.of(), BigDecimal.ZERO, BigDecimal.ZERO, null, null);
    }

    private CartView build(List<Line> lines, BigDecimal subtotal, BigDecimal discount, String code, String message) {
        int count = lines.stream().mapToInt(l -> Math.min(l.quantity(), l.stock())).sum();
        var total = subtotal.subtract(discount);
        var toFree = freeShippingAbove.subtract(total).max(BigDecimal.ZERO).setScale(0, RoundingMode.CEILING);
        return new CartView(lines, count, subtotal, discount, total, code, message, freeShippingAbove, toFree);
    }

    private BigDecimal subtotal(List<Line> lines) {
        return lines.stream().map(Line::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** One query for the whole cart, with current prices and stock. */
    private List<Line> lines(long cartId) {
        return jdbc.sql("""
                select ci.variant_id, ci.quantity, v.price, v.mrp, v.stock, v.options::text as options,
                       p.title, p.handle,
                       (select url from product_image i where i.product_id = p.id order by i.position limit 1) as image
                from cart_item ci
                join variant v on v.id = ci.variant_id
                join product p on p.id = v.product_id
                where ci.cart_id = :c and v.active and p.status = 'ACTIVE'
                order by ci.variant_id
                """).param("c", cartId).query((rs, i) -> {
            int qty = rs.getInt("quantity");
            int stock = rs.getInt("stock");
            int effective = Math.min(qty, stock);
            var price = rs.getBigDecimal("price");
            String issue = stock <= 0 ? "Out of stock" : qty > stock ? "Only " + stock + " left" : null;
            return new Line(rs.getLong("variant_id"), rs.getString("handle"), rs.getString("title"),
                    json.readValue(rs.getString("options"), new TypeReference<Map<String, String>>() {}),
                    rs.getString("image"), price, rs.getBigDecimal("mrp"), qty, stock,
                    price.multiply(BigDecimal.valueOf(effective)), issue);
        }).list();
    }
}

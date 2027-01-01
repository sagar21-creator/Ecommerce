package com.example.shop.order;

import com.example.shop.ShopSettings;
import com.example.shop.admin.AuditLog;
import com.example.shop.admin.OrderStatusChanged;
import com.example.shop.common.ResourceNotFoundException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Payment by UPI QR. The customer pays the shop's UPI ID; the order is released only when the money is
 * confirmed (owner, bank statement or bank alert). Each open payment gets its own amount, a few paise below
 * the order amount, so one bank credit can be matched to exactly one order.
 */
@Service
public class UpiService {
    public record Info(boolean enabled, String orderStatus, String paymentStatus, String upiId, String payeeName,
                       BigDecimal amount, String link, String utr, OffsetDateTime expiresAt) {}

    public record Paid(String orderNo, BigDecimal amount) {}

    private final JdbcClient jdbc;
    private final ShopSettings shop;
    private final OrderService orders;
    private final ApplicationEventPublisher events;
    private final AuditLog audit;

    public UpiService(JdbcClient jdbc, ShopSettings shop, OrderService orders, ApplicationEventPublisher events, AuditLog audit) {
        this.jdbc = jdbc;
        this.shop = shop;
        this.orders = orders;
        this.events = events;
        this.audit = audit;
    }

    // ---------- created together with the order ----------

    /** How long an amount stays reserved after it was handed out, so a late payment for a cancelled order cannot match a newer one. */
    static final int AMOUNT_COOLDOWN_DAYS = 7;

    /** Creates the payment row for an order. Tries amounts from the full price downwards until one is free and not used recently. */
    static void createPayment(JdbcClient jdbc, long orderId, BigDecimal payNow) {
        var tags = new ArrayList<Integer>();
        for (int k = 0; k < 100; k++) tags.add(k);
        Collections.shuffle(tags);
        for (int k : tags) {
            var amount = payNow.subtract(BigDecimal.valueOf(k, 2));
            if (amount.signum() <= 0) continue;
            int n = jdbc.sql("""
                    insert into payment(order_id, method, amount, upi_amount, status)
                    select :o, 'ONLINE', :a, :u, 'CREATED'
                     where not exists (select 1 from payment where upi_amount = :u and created_at > now() - make_interval(days => :days))
                    on conflict (upi_amount) where upi_amount is not null and status in ('CREATED','SUBMITTED') do nothing
                    """).param("o", orderId).param("a", payNow).param("u", amount).param("days", AMOUNT_COOLDOWN_DAYS).update();
            if (n == 1) return;
        }
        // every amount is taken (a very busy moment): fall back to the plain amount, matched by reference only
        jdbc.sql("insert into payment(order_id, method, amount, status) values (:o, 'ONLINE', :a, 'CREATED')")
                .param("o", orderId).param("a", payNow).update();
    }

    // ---------- what the customer sees ----------

    @Transactional(readOnly = true)
    public Info info(String orderNo, Long userId, String token) {
        orders.require(orderNo, userId, token);           // same access rule as the order page
        var row = jdbc.sql("""
                select o.status, o.created_at, p.status as pstatus, coalesce(p.upi_amount, p.amount) as amt, p.utr
                  from orders o join payment p on p.order_id = o.id and p.method = 'ONLINE'
                 where o.order_no = :n order by p.id desc limit 1
                """).param("n", orderNo).query((rs, i) -> new Object[] {rs.getString(1), rs.getObject(2, OffsetDateTime.class),
                rs.getString(3), rs.getBigDecimal(4), rs.getString(5)}).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        String upiId = shop.upiId();
        var amount = (BigDecimal) row[3];
        String link = upiId.isBlank() ? null : "upi://pay?pa=" + enc(upiId) + "&pn=" + enc(payee())
                + "&am=" + amount.toPlainString() + "&cu=INR&tn=" + enc("Order " + orderNo);
        var created = (OffsetDateTime) row[1];
        return new Info(!upiId.isBlank(), (String) row[0], (String) row[2], upiId, payee(), amount, link, (String) row[4],
                created.plusMinutes(30));
    }

    private String payee() {
        return shop.upiName().isBlank() ? "Shop" : shop.upiName();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /** The customer types the 12 digit bank reference after paying. */
    @Transactional
    public void submitUtr(String orderNo, Long userId, String token, String utr) {
        orders.require(orderNo, userId, token);
        var clean = utr == null ? "" : utr.replaceAll("\\s", "");
        if (!clean.matches("[0-9]{12}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The reference is 12 digits. Find it in your UPI app under the payment details.");
        }
        var p = jdbc.sql("""
                select p.id, p.status, o.status from payment p join orders o on o.id = p.order_id
                 where o.order_no = :n and p.method = 'ONLINE' order by p.id desc limit 1 for update of p
                """).param("n", orderNo).query((rs, i) -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)}).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        if (!"PENDING_PAYMENT".equals(p[2]) || !(p[1].equals("CREATED") || p[1].equals("SUBMITTED"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order is not waiting for payment");
        }
        try {
            jdbc.sql("update payment set utr = :u, status = 'SUBMITTED', submitted_at = now() where id = :id")
                    .param("u", clean).param("id", Long.parseLong(p[0])).update();
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This reference was already used for another order. Check the number.");
        }
    }

    // ---------- confirming ----------

    /** Marks the payment received and releases the order. Safe to call twice: the second call changes nothing. */
    @Transactional
    public Paid confirm(String orderNo, String via, String utr) {
        var o = jdbc.sql("select id, status from orders where order_no = :n for update").param("n", orderNo)
                .query((rs, i) -> new Object[] {rs.getLong(1), rs.getString(2)}).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        long orderId = (Long) o[0];
        String status = (String) o[1];
        if (!"PENDING_PAYMENT".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CANCELLED".equals(status)
                    ? "This order was cancelled before the payment was confirmed. Refund the customer by UPI."
                    : "This order is already confirmed");
        }
        var amount = jdbc.sql("""
                update payment set status = 'PAID', confirmed_at = now(), confirmed_via = :v, utr = coalesce(utr, :u)
                 where order_id = :o and method = 'ONLINE' and status in ('CREATED','SUBMITTED')
                returning coalesce(upi_amount, amount)
                """).param("v", via).param("u", utr).param("o", orderId).query(BigDecimal.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "No open payment on this order"));
        jdbc.sql("update orders set status = 'PLACED' where id = :id").param("id", orderId).update();
        audit.record("PAYMENT_CONFIRMED", "order", orderId, Map.of("orderNo", orderNo, "via", via, "amount", amount.toPlainString()));
        events.publishEvent(new OrderStatusChanged(orderNo, "PENDING_PAYMENT", "PLACED"));
        return new Paid(orderNo, amount);
    }

    /** The owner says the money did not arrive: the customer can enter the reference again. */
    @Transactional
    public void reject(String orderNo) {
        int n = jdbc.sql("""
                update payment set status = 'CREATED', utr = null, submitted_at = null
                 where status = 'SUBMITTED' and order_id = (select id from orders where order_no = :n)
                """).param("n", orderNo).update();
        if (n == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "No payment waiting for a check on this order");
        audit.record("PAYMENT_REJECTED", "order", null, Map.of("orderNo", orderNo));
    }

    /** Open payments, used by the statement matcher and the bank alert. */
    public record Open(String orderNo, BigDecimal expected, String utr, String status) {}

    @Transactional(readOnly = true)
    public List<Open> open() {
        return jdbc.sql("""
                select o.order_no, coalesce(p.upi_amount, p.amount), p.utr, p.status
                  from payment p join orders o on o.id = p.order_id
                 where p.method = 'ONLINE' and p.status in ('CREATED','SUBMITTED') and o.status = 'PENDING_PAYMENT'
                """).query((rs, i) -> new Open(rs.getString(1), rs.getBigDecimal(2), rs.getString(3), rs.getString(4))).list();
    }
}

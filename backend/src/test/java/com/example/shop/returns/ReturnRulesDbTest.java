package com.example.shop.returns;

import static org.junit.jupiter.api.Assertions.*;

import com.example.shop.order.OrderTokens;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Return rules against a real PostgreSQL. Runs in CI. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class ReturnRulesDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired ReturnService returns;
    @Value("${app.order-secret}") String secret;

    record Made(String orderNo, long itemId) {}

    private Made deliveredOrder(String no, int qty, double unitPrice, double discount) {
        long variant = jdbc.sql("select id from variant order by id limit 1").query(Long.class).single();
        var subtotal = qty * unitPrice;
        long oid = jdbc.sql("""
                insert into orders(order_no, contact_name, contact_email, contact_phone, delivery_type, subtotal, discount, total, status, delivered_at)
                values (:n, 'Test', 'test@example.com', '9999999999', 'PICKUP', :sub, :disc, :tot, 'DELIVERED', now()) returning id
                """).param("n", no).param("sub", subtotal).param("disc", discount).param("tot", subtotal - discount).query(Long.class).single();
        long item = jdbc.sql("""
                insert into order_item(order_id, variant_id, title, sku, mrp, unit_price, quantity)
                values (:o, :v, 'Test item', 'T-SKU', :p, :p, :q) returning id
                """).param("o", oid).param("v", variant).param("p", unitPrice).param("q", qty).query(Long.class).single();
        return new Made(no, item);
    }

    /** R-06 */
    @Test
    void sameItemCannotBeReturnedTwiceByRequestsSentTogether() throws Exception {
        var m = deliveredOrder("T-R06", 1, 500, 0);
        var token = OrderTokens.sign(secret, m.orderNo());
        var claim = new ReturnService.Claim(List.of(new ReturnService.ItemClaim(m.itemId(), 1, "DAMAGED")), "x", List.of());
        var pool = Executors.newFixedThreadPool(2);
        var latch = new java.util.concurrent.CountDownLatch(1);
        Callable<Boolean> attempt = () -> {
            latch.await();
            try { returns.file(m.orderNo(), null, token, claim); return true; } catch (Exception e) { return false; }
        };
        var a = pool.submit(attempt);
        var b = pool.submit(attempt);
        latch.countDown();
        int ok = (a.get() ? 1 : 0) + (b.get() ? 1 : 0);
        pool.shutdown();
        assertEquals(1, ok, "exactly one of two simultaneous requests may succeed");
        int rows = jdbc.sql("select count(*) from return_request where order_item_id = :i").param("i", m.itemId()).query(Integer.class).single();
        assertEquals(1, rows);
    }

    @Autowired AdminReturnService admin;

    /** R-07 */
    @Test
    void refundCannotExceedWhatWasPaidAfterTheCoupon() {
        var m = deliveredOrder("T-R07", 2, 500, 200);       // subtotal 1000, coupon 200
        long rid = jdbc.sql("""
                insert into return_request(order_item_id, order_id, quantity, reason, evidence_urls)
                select :i, o.id, 1, 'DAMAGED', '[]'::jsonb from orders o where o.order_no = :n returning id
                """).param("i", m.itemId()).param("n", m.orderNo()).query(Long.class).single();
        var tooMuch = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> admin.decide(rid, new AdminReturnService.Decision("REFUNDED", null, false, new java.math.BigDecimal("500.00"))));
        assertTrue(tooMuch.getReason().contains("400"), tooMuch.getReason());
        var row = admin.decide(rid, new AdminReturnService.Decision("REFUNDED", null, false, null));
        assertEquals(0, new java.math.BigDecimal("400.00").compareTo(row.refundAmount()));
    }

    /** R-13: each refunded return lands on the refunds-to-send list, also when one order has several. */
    @Test
    void refundedReturnsAreQueuedForPayment() {
        var m = deliveredOrder("T-R13", 2, 500, 0);
        var ids = new java.util.ArrayList<Long>();
        for (int k = 0; k < 2; k++) {
            ids.add(jdbc.sql("""
                    insert into return_request(order_item_id, order_id, quantity, reason, evidence_urls)
                    select :i, o.id, 1, 'DAMAGED', '[]'::jsonb from orders o where o.order_no = :n returning id
                    """).param("i", m.itemId()).param("n", m.orderNo()).query(Long.class).single());
        }
        for (long rid : ids) admin.decide(rid, new AdminReturnService.Decision("REFUNDED", null, false, null));
        int lines = jdbc.sql("select count(*) from refund_due where kind = 'RETURN' and status = 'PENDING' and amount = 500 and return_request_id in (:ids)")
                .param("ids", ids).query(Integer.class).single();
        assertEquals(2, lines);
        // the returns page shows where each refund stands, so the owner does not pay it twice
        var rows = admin.list("REFUNDED").stream().filter(x -> ids.contains(x.id())).toList();
        assertEquals(2, rows.size());
        assertTrue(rows.stream().allMatch(x -> "QUEUED".equals(x.refundState())));
        jdbc.sql("update refund_due set status = 'DONE', done_at = now() where return_request_id = :r").param("r", ids.get(0)).update();
        var after = admin.list("REFUNDED").stream().filter(x -> ids.contains(x.id())).toList();
        assertEquals(1, after.stream().filter(x -> "SENT".equals(x.refundState())).count());
        assertEquals(1, after.stream().filter(x -> "QUEUED".equals(x.refundState())).count());
    }

    /** R-14: rejecting an approved return that was restocked takes the units out of stock again. */
    @Test
    void rejectingAnApprovedRestockedReturnUndoesTheStock() {
        var m = deliveredOrder("T-R14", 2, 500, 0);
        long variant = jdbc.sql("select variant_id from order_item where id = :i").param("i", m.itemId()).query(Long.class).single();
        jdbc.sql("update variant set stock = 20 where id = :v").param("v", variant).update();
        long rid = jdbc.sql("""
                insert into return_request(order_item_id, order_id, quantity, reason, evidence_urls)
                select :i, o.id, 2, 'DAMAGED', '[]'::jsonb from orders o where o.order_no = :n returning id
                """).param("i", m.itemId()).param("n", m.orderNo()).query(Long.class).single();
        admin.decide(rid, new AdminReturnService.Decision("APPROVED", null, true, null));
        assertEquals(22, jdbc.sql("select stock from variant where id = :v").param("v", variant).query(Integer.class).single());
        admin.decide(rid, new AdminReturnService.Decision("REJECTED", "changed my mind", false, null));
        assertEquals(20, jdbc.sql("select stock from variant where id = :v").param("v", variant).query(Integer.class).single());
        assertFalse(jdbc.sql("select restock from return_request where id = :r").param("r", rid).query(Boolean.class).single());
    }
}

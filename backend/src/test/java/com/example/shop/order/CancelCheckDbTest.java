package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** R-11: cancelling or expiring an order that has a submitted payment reference leaves a bank check for the owner. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class CancelCheckDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired OrderExpiry expiry;

    private long order(String no, String age, String payStatus) {
        long oid = jdbc.sql("""
                insert into orders(order_no, contact_name, contact_email, contact_phone, delivery_type, subtotal, discount, total, status, created_at)
                values (:n, 'T', 't@example.com', '9999999999', 'PICKUP', 321.45, 0, 321.45, 'PENDING_PAYMENT', now() - cast(:age as interval)) returning id
                """).param("n", no).param("age", age).query(Long.class).single();
        jdbc.sql("insert into payment(order_id, method, amount, upi_amount, utr, status) values (:o, 'ONLINE', 321.45, 321.45, :u, :s)")
                .param("o", oid).param("u", payStatus.equals("SUBMITTED") ? "987654321098" : null).param("s", payStatus).update();
        return oid;
    }

    private String checkKind(long oid) {
        return jdbc.sql("select kind || ':' || amount from refund_due where order_id = :o").param("o", oid).query(String.class).optional().orElse(null);
    }

    @Test
    void expiredOrderWithSubmittedReferenceLeavesACheck() {
        long withRef = order("T-R11-A", "7 hours", "SUBMITTED");
        long noRef = order("T-R11-B", "2 hours", "CREATED");
        expiry.cancelUnpaid();
        assertEquals("CHECK:321.45", checkKind(withRef));
        assertNull(checkKind(noRef));
    }

    @Test
    void shopCancelHelperLeavesACheck() {
        long oid = order("T-R11-C", "10 minutes", "SUBMITTED");
        RefundDue.checkBank(jdbc, oid);
        RefundDue.checkBank(jdbc, oid); // twice is fine
        assertEquals("CHECK:321.45", checkKind(oid));
    }
}

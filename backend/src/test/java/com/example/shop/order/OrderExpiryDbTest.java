package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** R-12: a submitted UTR holds the order for hours, not days. Runs in CI against PostgreSQL. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class OrderExpiryDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired OrderExpiry expiry;

    private void order(String no, String age, String payStatus) {
        long oid = jdbc.sql("""
                insert into orders(order_no, contact_name, contact_email, contact_phone, delivery_type, subtotal, discount, total, status, created_at)
                values (:n, 'T', 't@example.com', '9999999999', 'PICKUP', 100, 0, 100, 'PENDING_PAYMENT', now() - cast(:age as interval)) returning id
                """).param("n", no).param("age", age).query(Long.class).single();
        jdbc.sql("insert into payment(order_id, method, amount, status) values (:o, 'ONLINE', 100, :s)")
                .param("o", oid).param("s", payStatus).update();
    }

    private String status(String no) {
        return jdbc.sql("select status from orders where order_no = :n").param("n", no).query(String.class).single();
    }

    @Test
    void submittedPaymentHoldsTheOrderForHoursOnly() {
        order("T-R12-NEW", "2 hours", "SUBMITTED");
        order("T-R12-OLD", "7 hours", "SUBMITTED");
        order("T-R12-NOPAY", "40 minutes", "CREATED");
        expiry.cancelUnpaid();
        assertEquals("PENDING_PAYMENT", status("T-R12-NEW"));
        assertEquals("CANCELLED", status("T-R12-OLD"));
        assertEquals("CANCELLED", status("T-R12-NOPAY"));
    }
}

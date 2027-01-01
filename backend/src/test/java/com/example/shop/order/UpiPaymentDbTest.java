package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Database rules of the UPI payment. Runs in CI, against a real PostgreSQL. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class UpiPaymentDbTest {
    @Autowired JdbcClient jdbc;

    private long order(String no, String status) {
        return jdbc.sql("""
                insert into orders(order_no, contact_name, contact_email, contact_phone, delivery_type, subtotal, total, status)
                values (:n, 'Test', 'test@example.com', '9999999999', 'PICKUP', 500, 500, :s) returning id
                """).param("n", no).param("s", status).query(Long.class).single();
    }

    /** R-03 */
    @Test
    void anAmountIsNotHandedOutAgainSoonAfterACancelledOrderHadIt() {
        long old = order("T-R03-OLD", "CANCELLED");
        jdbc.sql("insert into payment(order_id, method, amount, upi_amount, status) values (:o, 'ONLINE', 500, 499.50, 'FAILED')")
                .param("o", old).update();
        var amounts = new HashSet<BigDecimal>();
        for (int i = 0; i < 99; i++) {
            long id = order("T-R03-" + i, "PENDING_PAYMENT");
            UpiService.createPayment(jdbc, id, new BigDecimal("500.00"));
            amounts.add(jdbc.sql("select upi_amount from payment where order_id = :o").param("o", id).query(BigDecimal.class).single());
        }
        assertFalse(amounts.contains(new BigDecimal("499.50")), "a recently used amount must not be reused");
        assertEquals(99, amounts.size(), "every open order gets its own amount");
    }
}

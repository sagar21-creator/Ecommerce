package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** R-05: an alert that failed once must not be called DUPLICATE when it is sent again. Runs in CI. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest(properties = "app.alert-secret=test-secret-r05")
class BankAlertResendDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired BankAlertController hook;

    static final String ALERT = "Rs 777.31 credited to your A/c XX1234 on 02-01-27. UTR 345678901234. -Bank";

    @Test
    void failedAlertCanBeResentAndConfirms() {
        assertEquals("NO_MATCH", hook.alert(ALERT, "test-secret-r05").get("outcome")); // no order yet

        long oid = jdbc.sql("""
                insert into orders(order_no, contact_name, contact_email, contact_phone, delivery_type, subtotal, discount, total, status)
                values ('T-R05', 'T', 't@example.com', '9999999999', 'PICKUP', 777.31, 0, 777.31, 'PENDING_PAYMENT') returning id
                """).query(Long.class).single();
        jdbc.sql("insert into payment(order_id, method, amount, upi_amount, status) values (:o, 'ONLINE', 777.31, 777.31, 'CREATED')")
                .param("o", oid).update();

        assertEquals("CONFIRMED", hook.alert(ALERT, "test-secret-r05").get("outcome"));
        assertEquals("DUPLICATE", hook.alert(ALERT, "test-secret-r05").get("outcome")); // a real repeat is still ignored
    }
}

package com.example.shop.admin;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** R-16: actions taken with nobody signed in are still recorded. Runs in CI against PostgreSQL. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class AuditSystemDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired AuditLog audit;

    @Test
    void automaticActionIsRecordedAsAutomatic() {
        audit.record("PAYMENT_CONFIRMED", "order", 424242L, Map.of("via", "ALERT"));
        var row = jdbc.sql("select actor, user_id is null from audit_log where entity_id = 424242 and action = 'PAYMENT_CONFIRMED'")
                .query((rs, i) -> rs.getString(1) + ":" + rs.getBoolean(2)).single();
        assertEquals("automatic:true", row);
    }
}

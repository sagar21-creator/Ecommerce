package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import com.example.shop.ShopSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

/** R-15: no orders while there is no UPI ID to pay to. Runs in CI against PostgreSQL. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class OrdersNeedUpiDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired ShopSettings settings;
    @Autowired OrderService orders;

    @Test
    void orderIsRefusedWhenUpiIsNotSetUp() {
        jdbc.sql("insert into shop_setting (key, value) values ('upiId', '') on conflict (key) do update set value = ''").update();
        settings.refresh();
        var e = assertThrows(ResponseStatusException.class, () -> orders.place(null, null, null, null));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatusCode());
    }
}

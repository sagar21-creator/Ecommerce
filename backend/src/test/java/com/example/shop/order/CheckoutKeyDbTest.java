package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import com.example.shop.ShopSettings;
import com.example.shop.order.OrderDtos.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

/** R-10: an idempotency key reused for a different checkout is refused. Runs in CI against PostgreSQL. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class CheckoutKeyDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired ShopSettings settings;
    @Autowired OrderService orders;

    private PlaceRequest req(String total) {
        return new PlaceRequest(new Contact("Asha", "asha@example.com", "9876543210"), DeliveryType.PICKUP, null,
                PaymentMode.ONLINE, new BigDecimal(total), true);
    }

    @Test
    void fingerprintChangesWhenTheRequestChanges() {
        assertEquals(OrderService.fingerprint(req("500.00")), OrderService.fingerprint(req("500")));
        assertNotEquals(OrderService.fingerprint(req("500")), OrderService.fingerprint(req("650")));
    }

    @Test
    void reusedKeyWithDifferentRequestIsRefused() {
        jdbc.sql("insert into shop_setting (key, value) values ('upiId', 'shop@okbank') on conflict (key) do update set value = excluded.value").update();
        settings.refresh();
        jdbc.sql("""
                insert into orders(order_no, contact_name, contact_email, contact_phone, delivery_type, subtotal, discount, total, status, idempotency_key, idem_fingerprint)
                values ('T-R10', 'T', 't@example.com', '9999999999', 'PICKUP', 500, 0, 500, 'PENDING_PAYMENT', 'key-r10-test-0001', :fp)
                """).param("fp", OrderService.fingerprint(req("500"))).update();
        var e = assertThrows(ResponseStatusException.class, () -> orders.place(null, null, "key-r10-test-0001", req("650")));
        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
    }
}

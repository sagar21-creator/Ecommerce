package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import com.example.shop.ShopSettings;
import com.example.shop.cart.CartService;
import com.example.shop.order.OrderDtos.*;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** R-18: checkout, stock and payment creation against a real PostgreSQL. Runs in CI. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class CheckoutDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired ShopSettings settings;
    @Autowired CartService carts;
    @Autowired OrderService orders;

    long variant;

    @BeforeEach
    void setUp() {
        jdbc.sql("insert into shop_setting (key, value) values ('upiId', 'shop@okbank') on conflict (key) do update set value = excluded.value").update();
        settings.refresh();
        variant = jdbc.sql("select id from variant where active order by id limit 1").query(Long.class).single();
    }

    private void stock(int n) { jdbc.sql("update variant set stock = :n where id = :v").param("n", n).param("v", variant).update(); }
    private int stock() { return jdbc.sql("select stock from variant where id = :v").param("v", variant).query(Integer.class).single(); }

    private long cart(int qty) {
        long id = carts.cartFor(null, UUID.randomUUID(), true);
        carts.add(id, variant, qty);
        return id;
    }

    private PlaceRequest request(long cartId, String who) {
        var q = carts.quote(cartId, false);
        return new PlaceRequest(new Contact(who, who.toLowerCase() + "@example.com", "9876543210"), DeliveryType.PICKUP, null,
                PaymentMode.ONLINE, q.subtotal().subtract(q.discount()), true);
    }

    @Test
    void placingAnOrderTakesStockCreatesPaymentAndEmptiesTheCart() {
        stock(5);
        long c = cart(2);
        var req = request(c, "Asha");
        var view = orders.place(c, null, "key-r18-place-0001", req);

        assertEquals("PENDING_PAYMENT", view.status());
        assertEquals(3, stock());
        var pay = jdbc.sql("select p.status from payment p join orders o on o.id = p.order_id where o.order_no = :n")
                .param("n", view.orderNo()).query(String.class).single();
        var amount = jdbc.sql("select p.amount from payment p join orders o on o.id = p.order_id where o.order_no = :n")
                .param("n", view.orderNo()).query(java.math.BigDecimal.class).single();
        assertEquals("CREATED", pay);
        assertEquals(0, req.expectedTotal().compareTo(amount));
        assertTrue(carts.quote(c, false).lines().isEmpty());

        // a double tap or retry with the same key gives back the same order, not a second one
        var again = orders.place(c, null, "key-r18-place-0001", req);
        assertEquals(view.orderNo(), again.orderNo());
        assertEquals(3, stock());
    }

    @Test
    void twoBuyersOfTheLastItemCannotBothSucceed() throws Exception {
        stock(1);
        long c1 = cart(1), c2 = cart(1);
        var r1 = request(c1, "Ravi");
        var r2 = request(c2, "Sita");
        var pool = Executors.newFixedThreadPool(2);
        var go = new CountDownLatch(1);
        Callable<Boolean> a = () -> { go.await(); try { orders.place(c1, null, null, r1); return true; } catch (Exception e) { return false; } };
        Callable<Boolean> b = () -> { go.await(); try { orders.place(c2, null, null, r2); return true; } catch (Exception e) { return false; } };
        var fa = pool.submit(a);
        var fb = pool.submit(b);
        go.countDown();
        int ok = (fa.get() ? 1 : 0) + (fb.get() ? 1 : 0);
        pool.shutdown();
        assertEquals(1, ok);
        assertEquals(0, stock());
    }
}

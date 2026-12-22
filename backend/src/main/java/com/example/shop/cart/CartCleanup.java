package com.example.shop.cart;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Nightly job: removes guest carts nobody has touched for 30 days. Safe to run on several servers at once. */
@Component
public class CartCleanup {
    private static final Logger log = LoggerFactory.getLogger(CartCleanup.class);
    private final JdbcClient jdbc;

    public CartCleanup(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void removeOldGuestCarts() {
        int n = jdbc.sql("delete from cart where user_id is null and updated_at < now() - interval '30 days'").update();
        log.info("Removed {} old guest carts", n);
    }
}

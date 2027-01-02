package com.example.shop.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Every 5 minutes: cancels orders unpaid for 30 minutes and puts their stock back. */
@Component
public class OrderExpiry {
    private static final Logger log = LoggerFactory.getLogger(OrderExpiry.class);
    private final JdbcClient jdbc;

    public OrderExpiry(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelay = 5 * 60 * 1000, initialDelay = 60 * 1000)
    @Transactional
    public void cancelUnpaid() {
        int n = jdbc.sql("""
                with expired as (
                  update orders set status = 'CANCELLED'
                  where status = 'PENDING_PAYMENT'
                    and ((created_at < now() - interval '30 minutes'
                          and not exists (select 1 from payment p where p.order_id = orders.id and p.status = 'SUBMITTED'))
                      or created_at < now() - interval '6 hours')
                  returning id),
                checks as (
                  insert into refund_due(order_id, amount, fee, kind)
                  select p.order_id, coalesce(p.upi_amount, p.amount), 0, 'CHECK' from payment p
                   where p.order_id in (select id from expired) and p.method = 'ONLINE' and p.status = 'SUBMITTED'
                     and coalesce(p.upi_amount, p.amount) > 0
                  on conflict (order_id) where return_request_id is null do nothing returning 1),
                failed as (
                  update payment set status = 'FAILED' where order_id in (select id from expired)
                    and status in ('CREATED','SUBMITTED') returning 1),
                items as (
                  select oi.variant_id, sum(oi.quantity) as q
                  from order_item oi join expired e on e.id = oi.order_id group by oi.variant_id),
                restored as (
                  update variant v set stock = v.stock + i.q from items i where v.id = i.variant_id
                  returning v.id, i.q),
                moves as (
                  insert into stock_movement(variant_id, quantity, reason)
                  select id, q, 'ADJUST' from restored returning 1)
                select count(*) from expired where (select count(*) from failed) >= 0 and (select count(*) from checks) >= 0
                """).query(Integer.class).single();
        if (n > 0) log.info("Cancelled {} unpaid orders", n);
    }
}

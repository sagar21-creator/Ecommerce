package com.example.shop.order;

import com.example.shop.ShopSettings;
import com.example.shop.admin.OrderStatusChanged;
import com.example.shop.common.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** A customer cancels their own order: unpaid at any time, paid within the window and before it is packed. */
@Service
public class CancelService {
    public record Info(boolean canCancel, String reason, OffsetDateTime until, BigDecimal paid, BigDecimal fee, BigDecimal refund) {}

    private final JdbcClient jdbc;
    private final ShopSettings shop;
    private final OrderService orders;
    private final ApplicationEventPublisher events;

    public CancelService(JdbcClient jdbc, ShopSettings shop, OrderService orders, ApplicationEventPublisher events) {
        this.jdbc = jdbc;
        this.shop = shop;
        this.orders = orders;
        this.events = events;
    }

    private record Row(long id, String status, OffsetDateTime created, BigDecimal paid, boolean checking) {}

    private Row row(String orderNo, boolean lock) {
        return jdbc.sql("""
                select o.id, o.status, o.created_at,
                       coalesce((select sum(coalesce(p.upi_amount, p.amount)) from payment p where p.order_id = o.id and p.method = 'ONLINE' and p.status = 'PAID'), 0),
                       exists (select 1 from payment p where p.order_id = o.id and p.status = 'SUBMITTED')
                  from orders o where o.order_no = :n""" + (lock ? " for update of o" : ""))
                .param("n", orderNo).query((rs, i) -> new Row(rs.getLong(1), rs.getString(2), rs.getObject(3, OffsetDateTime.class),
                        rs.getBigDecimal(4), rs.getBoolean(5))).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private Info decide(Row r) {
        var until = r.created().plusHours(shop.cancelWindowHours());
        var fee = CancelMath.fee(r.paid(), shop.cancelFeePercent(), shop.cancelFeeMin());
        var refund = r.paid().subtract(fee);
        if (r.status().equals("PENDING_PAYMENT")) {
            if (r.checking()) return new Info(false, "We are checking your payment. Please wait for the result, or contact us.", null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
            return new Info(true, null, null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        if (!r.status().equals("PLACED")) {
            return new Info(false, r.status().equals("CANCELLED") ? "This order is already cancelled."
                    : "This order can no longer be cancelled here. Please contact us.", until, r.paid(), fee, refund);
        }
        if (OffsetDateTime.now().isAfter(until)) {
            return new Info(false, "Orders can be cancelled within " + shop.cancelWindowHours() + " hours of ordering. Please contact us.", until, r.paid(), fee, refund);
        }
        return new Info(true, null, until, r.paid(), fee, refund);
    }

    @Transactional(readOnly = true)
    public Info info(String orderNo, Long userId, String token) {
        orders.require(orderNo, userId, token);
        return decide(row(orderNo, false));
    }

    @Transactional
    public Info cancel(String orderNo, Long userId, String token) {
        orders.require(orderNo, userId, token);
        var r = row(orderNo, true);
        var d = decide(r);
        if (!d.canCancel()) throw new ResponseStatusException(HttpStatus.CONFLICT, d.reason());
        jdbc.sql("update orders set status = 'CANCELLED', cancelled_at = now(), cancelled_by = 'CUSTOMER' where id = :id").param("id", r.id()).update();
        jdbc.sql("""
                with items as (select variant_id, sum(quantity) as q from order_item where order_id = :id group by variant_id),
                restored as (update variant v set stock = v.stock + i.q from items i where v.id = i.variant_id returning v.id, i.q)
                insert into stock_movement(variant_id, quantity, reason) select id, q, 'ADJUST' from restored
                """).param("id", r.id()).update();
        jdbc.sql("update payment set status = 'FAILED' where order_id = :id and status in ('CREATED','SUBMITTED')").param("id", r.id()).update();
        RefundDue.create(jdbc, r.id(), shop.cancelFeePercent(), shop.cancelFeeMin());
        events.publishEvent(new OrderStatusChanged(orderNo, r.status(), "CANCELLED"));
        return d;
    }
}

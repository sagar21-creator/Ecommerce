package com.example.shop.admin;

import com.example.shop.admin.AdminDtos.*;
import com.example.shop.common.ResourceNotFoundException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AdminOrderService {
    private static final int PAGE = 20;
    private static final Map<String, List<String>> NEXT = Map.of(
            "PENDING_PAYMENT", List.of("CANCELLED"),   // it becomes PLACED only when the payment is confirmed (Admin > Payments)
            "PLACED", List.of("PACKED", "CANCELLED"),
            "PACKED", List.of("SHIPPED", "READY_FOR_PICKUP", "CANCELLED"),
            "SHIPPED", List.of("DELIVERED"),
            "READY_FOR_PICKUP", List.of("DELIVERED"),
            "DELIVERED", List.of());   // returns are handled one item at a time in Admin > Returns, which restocks and queues the refund

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;

    private final AuditLog audit;

    public AdminOrderService(JdbcClient jdbc, JsonMapper json, ApplicationEventPublisher events, AuditLog audit) {
        this.audit = audit;
        this.jdbc = jdbc;
        this.json = json;
        this.events = events;
    }

    /** Statuses an order can move to, depending on how it is delivered. */
    static List<String> next(String status, String deliveryType) {
        var all = new ArrayList<>(NEXT.getOrDefault(status, List.of()));
        if ("COURIER".equals(deliveryType)) all.remove("READY_FOR_PICKUP");
        else all.remove("SHIPPED");
        return all;
    }

    private static OrderRow row(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new OrderRow(rs.getString("order_no"), rs.getString("status"), rs.getString("contact_name"),
                rs.getString("delivery_type"), rs.getBigDecimal("total"), rs.getBigDecimal("cod_amount"),
                rs.getInt("items"), rs.getObject("created_at", java.time.OffsetDateTime.class));
    }

    private static final String ROW_SQL = """
            select o.order_no, o.status, o.contact_name, o.delivery_type, o.total, o.cod_amount, o.created_at,
                   (select coalesce(sum(quantity), 0) from order_item where order_id = o.id) as items
              from orders o
            """;

    @Transactional(readOnly = true)
    public AdminDtos.Page<OrderRow> list(String status, String q, int page) {
        var rows = jdbc.sql(ROW_SQL + """
                 where (:status = '' or o.status = :status)
                   and (:q = '' or o.order_no ilike '%' || :q || '%' or o.contact_name ilike '%' || :q || '%'
                        or o.contact_phone like '%' || :q || '%')
                 order by o.created_at desc limit :lim offset :off
                """)
                .param("status", status).param("q", q.strip())
                .param("lim", PAGE + 1).param("off", Math.max(page, 0) * PAGE)
                .query((rs, n) -> row(rs)).list();
        boolean more = rows.size() > PAGE;
        return new AdminDtos.Page<>(more ? rows.subList(0, PAGE) : rows, Math.max(page, 0), more);
    }

    @Transactional(readOnly = true)
    public OrderDetail detail(String orderNo) {
        var base = jdbc.sql(ROW_SQL + " where o.order_no = :n").param("n", orderNo).query((rs, n) -> row(rs)).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        return jdbc.sql("""
                select o.contact_email, o.contact_phone, o.shipping_address::text as addr, o.pickup_code, c.code as coupon,
                       o.subtotal, o.discount, o.shipping_fee,
                       (select s.courier from shipment s where s.order_id = o.id order by s.id desc limit 1) as courier,
                       (select s.tracking_no from shipment s where s.order_id = o.id order by s.id desc limit 1) as tracking,
                       o.id
                  from orders o left join coupon c on c.id = o.coupon_id where o.order_no = :n
                """).param("n", orderNo).query((rs, n) -> {
            Map<String, Object> address = rs.getString("addr") == null ? null
                    : json.readValue(rs.getString("addr"), new TypeReference<Map<String, Object>>() {});
            var lines = jdbc.sql("select title, sku, unit_price, quantity from order_item where order_id = :id order by id")
                    .param("id", rs.getLong("id"))
                    .query((r, i) -> new OrderLine(r.getString(1), r.getString(2), r.getBigDecimal(3), r.getInt(4))).list();
            return new OrderDetail(base, rs.getString("contact_email"), rs.getString("contact_phone"), address,
                    rs.getString("pickup_code"), rs.getString("coupon"), rs.getBigDecimal("subtotal"),
                    rs.getBigDecimal("discount"), rs.getBigDecimal("shipping_fee"), rs.getString("courier"),
                    rs.getString("tracking"), lines, next(base.status(), base.deliveryType()));
        }).single();
    }

    private record Locked(long id, String status, String type) {}

    @Transactional
    public OrderDetail change(String orderNo, StatusChange c) {
        var o = jdbc.sql("select id, status, delivery_type from orders where order_no = :n for update")
                .param("n", orderNo).query((rs, n) -> new Locked(rs.getLong(1), rs.getString(2), rs.getString(3))).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        var to = c.status();
        if (!next(o.status(), o.type()).contains(to)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An order that is " + o.status() + " cannot be moved to " + to);
        }
        if ("SHIPPED".equals(to) && (blank(c.courier()) || blank(c.trackingNo()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter the courier name and tracking number");
        }
        jdbc.sql("update orders set status = :s where id = :id").param("s", to).param("id", o.id()).update();

        if ("CANCELLED".equals(to)) {
            jdbc.sql("""
                    with items as (select variant_id, sum(quantity) as q from order_item where order_id = :id group by variant_id),
                    restored as (update variant v set stock = v.stock + i.q from items i where v.id = i.variant_id returning v.id, i.q)
                    insert into stock_movement(variant_id, quantity, reason) select id, q, 'ADJUST' from restored
                    """).param("id", o.id()).update();
        }
        if ("CANCELLED".equals(to)) {
            jdbc.sql("update orders set cancelled_at = now(), cancelled_by = 'SHOP' where id = :id").param("id", o.id()).update();
            // the shop cancelled, so the customer gets everything back: no charge
            com.example.shop.order.RefundDue.create(jdbc, o.id(), java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO);
        }
        if ("CANCELLED".equals(to) && "PENDING_PAYMENT".equals(o.status())) {
            com.example.shop.order.RefundDue.checkBank(jdbc, o.id());   // R-11
            jdbc.sql("update payment set status = 'FAILED' where order_id = :id and status in ('CREATED','SUBMITTED')").param("id", o.id()).update();
        }
        if ("SHIPPED".equals(to)) {
            jdbc.sql("insert into shipment(order_id, courier, tracking_no, status, shipped_at) values (:id, :c, :t, 'SHIPPED', now())")
                    .param("id", o.id()).param("c", c.courier().strip()).param("t", c.trackingNo().strip()).update();
        }
        if ("DELIVERED".equals(to)) {
            jdbc.sql("update orders set delivered_at = now() where id = :id").param("id", o.id()).update();
            jdbc.sql("update shipment set status = 'DELIVERED', delivered_at = now() where order_id = :id").param("id", o.id()).update();
        }
        audit.record("ORDER_STATUS", "order", o.id(), java.util.Map.of("orderNo", orderNo, "from", o.status(), "to", to));
        events.publishEvent(new OrderStatusChanged(orderNo, o.status(), to));
        return detail(orderNo);
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        long today = jdbc.sql("""
                select count(*) from orders where status <> 'PENDING_PAYMENT'
                   and (created_at at time zone 'Asia/Kolkata')::date = (now() at time zone 'Asia/Kolkata')::date
                """).query(Long.class).single();
        long toShip = jdbc.sql("select count(*) from orders where status in ('PLACED','PACKED')").query(Long.class).single();
        long pending = jdbc.sql("select count(*) from orders where status = 'PENDING_PAYMENT'").query(Long.class).single();
        BigDecimal revenue = jdbc.sql("""
                select coalesce(sum(total), 0) from orders
                 where status in ('PLACED','PACKED','SHIPPED','READY_FOR_PICKUP','DELIVERED') and created_at > now() - interval '30 days'
                """).query(BigDecimal.class).single();
        var low = jdbc.sql("""
                select p.title, v.sku, v.stock from variant v join product p on p.id = v.product_id
                 where v.active and p.status = 'ACTIVE' and v.stock <= 5 order by v.stock, p.title limit 10
                """).query((rs, n) -> new LowStock(rs.getString(1), rs.getString(2), rs.getInt(3))).list();
        var recent = jdbc.sql(ROW_SQL + " order by o.created_at desc limit 8").query((rs, n) -> row(rs)).list();
        return new Dashboard(today, toShip, pending, revenue, low, recent);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}

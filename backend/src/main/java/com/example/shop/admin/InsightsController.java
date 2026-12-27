package com.example.shop.admin;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/** Customers, reports and inventory. Owner only (see SecurityConfig). Read-only except the bulk stock update. */
@RestController
@RequestMapping("/api/admin")
public class InsightsController {
    public record Customer(String email, String name, String phone, int orders, BigDecimal spent, OffsetDateTime lastOrder, boolean hasAccount) {}
    public record Day(String day, int orders, BigDecimal revenue) {}
    public record TopProduct(String title, int units, BigDecimal revenue, BigDecimal profit) {}
    public record CouponUse(String code, int orders, BigDecimal discount) {}
    public record Report(List<Day> days, List<TopProduct> top, List<CouponUse> coupons, BigDecimal revenue, int orders, BigDecimal averageOrder) {}
    public record StockRow(long variantId, String title, String sku, String options, int stock, boolean active) {}
    public record StockSet(long variantId, int stock) {}
    public record Move(String reason, int quantity, OffsetDateTime at) {}

    private static final String PAID = "('PLACED','PACKED','SHIPPED','READY_FOR_PICKUP','DELIVERED')";
    private final JdbcClient jdbc;
    private final AdminCatalogService catalog;

    public InsightsController(JdbcClient jdbc, AdminCatalogService catalog) {
        this.jdbc = jdbc;
        this.catalog = catalog;
    }

    /** Everyone who ordered, guests included, grouped by email. */
    @GetMapping("/customers")
    List<Customer> customers(@RequestParam(defaultValue = "") String q) {
        return jdbc.sql("""
                select lower(contact_email), max(contact_name), max(contact_phone), count(*)::int,
                       coalesce(sum(total) filter (where status in %s), 0), max(created_at), bool_or(user_id is not null)
                  from orders
                 where :q = '' or contact_email ilike '%%' || :q || '%%' or contact_name ilike '%%' || :q || '%%' or contact_phone like '%%' || :q || '%%'
                 group by lower(contact_email) order by max(created_at) desc limit 200
                """.formatted(PAID)).param("q", q.strip())
                .query((rs, i) -> new Customer(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getBigDecimal(5),
                        rs.getObject(6, OffsetDateTime.class), rs.getBoolean(7))).list();
    }

    @GetMapping("/reports")
    Report report(@RequestParam(defaultValue = "30") int days) {
        int d = Math.max(1, Math.min(days, 365));
        var perDay = jdbc.sql("""
                select to_char((created_at at time zone 'Asia/Kolkata')::date, 'YYYY-MM-DD') as day, count(*)::int, sum(total)
                  from orders where status in %s and created_at > now() - make_interval(days => :d)
                 group by 1 order by 1
                """.formatted(PAID)).param("d", d).query((rs, i) -> new Day(rs.getString(1), rs.getInt(2), rs.getBigDecimal(3))).list();
        var top = jdbc.sql("""
                select i.title, sum(i.quantity)::int, sum(i.unit_price * i.quantity),
                       case when bool_and(i.unit_cost is not null) then sum((i.unit_price - i.unit_cost) * i.quantity) end
                  from order_item i join orders o on o.id = i.order_id
                 where o.status in %s and o.created_at > now() - make_interval(days => :d)
                 group by i.title order by sum(i.unit_price * i.quantity) desc limit 15
                """.formatted(PAID)).param("d", d).query((rs, i) -> new TopProduct(rs.getString(1), rs.getInt(2), rs.getBigDecimal(3), rs.getBigDecimal(4))).list();
        var coupons = jdbc.sql("""
                select c.code, count(*)::int, sum(o.discount) from orders o join coupon c on c.id = o.coupon_id
                 where o.status in %s and o.created_at > now() - make_interval(days => :d) group by c.code order by 2 desc
                """.formatted(PAID)).param("d", d).query((rs, i) -> new CouponUse(rs.getString(1), rs.getInt(2), rs.getBigDecimal(3))).list();
        var revenue = perDay.stream().map(Day::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        int orders = perDay.stream().mapToInt(Day::orders).sum();
        var avg = orders == 0 ? BigDecimal.ZERO : revenue.divide(BigDecimal.valueOf(orders), 2, java.math.RoundingMode.HALF_UP);
        return new Report(perDay, top, coupons, revenue, orders, avg);
    }

    /** Orders as a spreadsheet file. Cells that start with = + - @ get a leading quote so Excel will not run them as formulas. */
    @GetMapping(value = "/reports/orders.csv", produces = "text/csv")
    ResponseEntity<String> ordersCsv(@RequestParam(defaultValue = "30") int days) {
        int d = Math.max(1, Math.min(days, 365));
        var sb = new StringBuilder("Order,Date,Status,Customer,Phone,Delivery,Subtotal,Discount,Shipping,Total,COD amount\n");
        jdbc.sql("""
                select order_no, to_char(created_at at time zone 'Asia/Kolkata', 'YYYY-MM-DD HH24:MI'), status, contact_name, contact_phone,
                       delivery_type, subtotal, discount, shipping_fee, total, cod_amount
                  from orders where created_at > now() - make_interval(days => :d) order by created_at desc
                """).param("d", d).query((rs, i) -> {
            for (int c = 1; c <= 11; c++) sb.append(csv(rs.getString(c))).append(c < 11 ? "," : "\n");
            return 0;
        }).list();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header("Content-Disposition", "attachment; filename=\"orders-last-" + d + "-days.csv\"").body("\uFEFF" + sb);
    }

    static String csv(String v) {
        if (v == null) return "";
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0 && !v.matches("-?[0-9.]+")) v = "'" + v;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    @GetMapping("/inventory")
    List<StockRow> inventory(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "false") boolean low) {
        return jdbc.sql("""
                select v.id, p.title, v.sku, v.options::text, v.stock, v.active
                  from variant v join product p on p.id = v.product_id
                 where (:q = '' or p.title ilike '%%' || :q || '%%' or v.sku ilike '%%' || :q || '%%') and (not :low or v.stock <= 5)
                 order by v.stock, p.title limit 300
                """.formatted()).param("q", q.strip()).param("low", low)
                .query((rs, i) -> new StockRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5), rs.getBoolean(6))).list();
    }

    @PutMapping("/inventory")
    int setStock(@RequestBody List<StockSet> changes) {
        if (changes.size() > 300) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Too many changes at once");
        for (var c : changes) {
            if (c.stock() < 0) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Stock cannot be negative");
            catalog.setStock(c.variantId(), c.stock());
        }
        return changes.size();
    }

    @GetMapping("/inventory/{variantId}/history")
    List<Move> history(@PathVariable long variantId) {
        return jdbc.sql("select reason, quantity, created_at from stock_movement where variant_id = :v order by id desc limit 30")
                .param("v", variantId).query((rs, i) -> new Move(rs.getString(1), rs.getInt(2), rs.getObject(3, OffsetDateTime.class))).list();
    }
}

package com.example.shop.returns;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Staff decide on return requests. Refunds are recorded here and paid back by hand until online payments are connected. */
@Service
public class AdminReturnService {
    public record Row(long id, String orderNo, String customer, String email, String phone, String title, int quantity,
                      String reason, String status, String note, String adminNote, List<String> evidence,
                      boolean restock, BigDecimal refundAmount, OffsetDateTime createdAt,
                      /** null, QUEUED (on the refunds-to-send list) or SENT (ticked off there) */ String refundState) {}
    public record Decision(String status, String adminNote, boolean restock, BigDecimal refundAmount) {}

    private static final Set<String> NEXT = Set.of("APPROVED", "REJECTED", "REFUNDED");
    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;

    private final com.example.shop.admin.AuditLog audit;

    public AdminReturnService(JdbcClient jdbc, JsonMapper json, ApplicationEventPublisher events, com.example.shop.admin.AuditLog audit) {
        this.audit = audit;
        this.jdbc = jdbc;
        this.json = json;
        this.events = events;
    }

    private static final String SQL = """
            select r.id, o.order_no, o.contact_name, o.contact_email, o.contact_phone, i.title, r.quantity, r.reason, r.status,
                   r.note, r.admin_note, r.evidence_urls::text, r.restock, r.refund_amount, r.created_at,
                   (select case d.status when 'DONE' then 'SENT' else 'QUEUED' end from refund_due d where d.return_request_id = r.id)
              from return_request r join order_item i on i.id = r.order_item_id join orders o on o.id = r.order_id
            """;

    private Row row(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Row(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6),
                rs.getInt(7), rs.getString(8), rs.getString(9), rs.getString(10), rs.getString(11),
                json.readValue(rs.getString(12), new TypeReference<List<String>>() {}), rs.getBoolean(13),
                rs.getBigDecimal(14), rs.getObject(15, OffsetDateTime.class), rs.getString(16));
    }

    @Transactional(readOnly = true)
    public List<Row> list(String status) {
        var s = status == null || status.isBlank() ? "" : status;
        return jdbc.sql(SQL + " where (:s = '' or r.status = :s) order by (r.status = 'OPEN') desc, r.created_at desc limit 200")
                .param("s", s).query((rs, n) -> row(rs)).list();
    }

    @Transactional
    public Row decide(long id, Decision d) {
        if (!NEXT.contains(d.status())) throw bad("Choose approve, reject or refunded");
        var cur = jdbc.sql("select r.status, r.quantity, i.variant_id, i.unit_price, i.title, o.order_no, r.restock, i.quantity, o.subtotal, o.discount, r.order_item_id from return_request r " +
                        "join order_item i on i.id = r.order_item_id join orders o on o.id = r.order_id where r.id = :id for update of r")
                .param("id", id).query((rs, n) -> new Object[] {rs.getString(1), rs.getInt(2), rs.getLong(3), rs.getBigDecimal(4),
                        rs.getString(5), rs.getString(6), rs.getBoolean(7), rs.getInt(8), rs.getBigDecimal(9), rs.getBigDecimal(10), rs.getLong(11)}).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var from = (String) cur[0];
        int qty = (Integer) cur[1];
        var unit = (BigDecimal) cur[3];
        boolean allowed = switch (from) {
            case "OPEN" -> true;
            case "APPROVED" -> d.status().equals("REFUNDED") || d.status().equals("REJECTED");
            default -> false;
        };
        if (!allowed) throw bad("This request is already " + from.toLowerCase());
        var note = d.adminNote() == null ? null : d.adminNote().strip();
        if (note != null && note.length() > 500) throw bad("Note is too long");
        BigDecimal refund = null;
        if (d.status().equals("REFUNDED")) {
            var subtotal = (BigDecimal) cur[8];
            var discount = (BigDecimal) cur[9];
            // what was really paid for these units: the price minus the coupon share
            var limit = RefundMath.maxRefund(unit, qty, subtotal, discount);
            // and never more than was paid for the whole item line, counting refunds already given for it
            var lineNet = RefundMath.maxRefund(unit, (Integer) cur[7], subtotal, discount);
            var already = jdbc.sql("select coalesce(sum(refund_amount), 0) from return_request where order_item_id = :i and status = 'REFUNDED' and id <> :id")
                    .param("i", cur[10]).param("id", id).query(BigDecimal.class).single();
            limit = limit.min(lineNet.subtract(already));
            refund = d.refundAmount() != null ? d.refundAmount() : limit;
            if (refund.signum() <= 0 || refund.compareTo(limit) > 0) {
                throw bad("Refund must be more than 0 and at most " + limit.max(BigDecimal.ZERO).toPlainString() + " (the price paid, after any coupon discount)");
            }
        }
        boolean restock = d.restock() && !(Boolean) cur[6] && !d.status().equals("REJECTED");
        // R-14: rejecting a request that was approved with restock takes those units back out of stock
        boolean unstock = d.status().equals("REJECTED") && (Boolean) cur[6];
        if (unstock) {
            int taken = jdbc.sql("update variant set stock = stock - :q where id = :v and stock >= :q").param("q", qty).param("v", cur[2]).update();
            if (taken == 0) throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "These units were already put back in stock and sold. Fix the stock first, then reject this request.");
            jdbc.sql("insert into stock_movement(variant_id, quantity, reason) values (:v, :q, 'ADJUST')").param("v", cur[2]).param("q", -qty).update();
        }
        jdbc.sql("""
                update return_request set status = :s, admin_note = coalesce(:n, admin_note), refund_amount = coalesce(:ra, refund_amount),
                       restock = (restock and not :un) or :rs, resolved_at = case when :s = 'APPROVED' then null else now() end where id = :id
                """).param("s", d.status()).param("n", note).param("ra", refund).param("rs", restock).param("un", unstock).param("id", id).update();
        if (refund != null) {
            // the money goes back by UPI by hand: put it on the owner's "refunds to send" list
            jdbc.sql("""
                    insert into refund_due(order_id, amount, fee, kind, return_request_id)
                    select r.order_id, :a, 0, 'RETURN', r.id from return_request r where r.id = :id
                    on conflict (return_request_id) where return_request_id is not null do nothing
                    """).param("a", refund).param("id", id).update();
        }
        if (restock) {
            jdbc.sql("update variant set stock = stock + :q where id = :v").param("q", qty).param("v", cur[2]).update();
            jdbc.sql("insert into stock_movement(variant_id, quantity, reason) values (:v, :q, 'RETURN')").param("v", cur[2]).param("q", qty).update();
        }
        audit.record("RETURN_DECISION", "return", id, java.util.Map.of("orderNo", (String) cur[5], "status", d.status(), "refund", String.valueOf(refund), "restock", restock));
        events.publishEvent(new ReturnEvents.Decided((String) cur[5], (String) cur[4], d.status(), note));
        return jdbc.sql(SQL + " where r.id = :id").param("id", id).query((rs, n) -> row(rs)).single();
    }

    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
}

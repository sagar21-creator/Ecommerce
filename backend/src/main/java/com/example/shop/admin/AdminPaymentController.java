package com.example.shop.admin;

import com.example.shop.ShopSettings;
import com.example.shop.order.BankMatcher;
import com.example.shop.order.UpiService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Owner only: check UPI payments, upload a bank statement, see bank alerts, set the UPI ID. */
@RestController
@RequestMapping("/api/admin/payments")
public class AdminPaymentController {
    public record Waiting(String orderNo, String customer, BigDecimal expected, String utr, String status,
                          OffsetDateTime submittedAt, OffsetDateTime createdAt) {}
    public record Alert(OffsetDateTime receivedAt, BigDecimal amount, String utr, String orderNo, String outcome) {}
    public record Queue(List<Waiting> waiting, List<Alert> alerts) {}
    public record Confirm(BigDecimal receivedAmount, String utr) {}
    public record UpiSettings(String upiId, String payeeName, Integer cancelWindowHours, BigDecimal cancelFeePercent, BigDecimal cancelFeeMin) {}
    public record Refund(long id, String orderNo, String customer, String phone, BigDecimal amount, BigDecimal fee, String status,
                         String reference, OffsetDateTime createdAt, String cancelledBy, String kind) {}
    public record RefundDone(String reference) {}
    public record StatementResult(List<BankMatcher.Match> matches, List<String> confirmed) {}

    private final JdbcClient jdbc;
    private final UpiService upi;
    private final ShopSettings settings;
    private final AuditLog audit;

    public AdminPaymentController(JdbcClient jdbc, UpiService upi, ShopSettings settings, AuditLog audit) {
        this.jdbc = jdbc;
        this.upi = upi;
        this.settings = settings;
        this.audit = audit;
    }

    @GetMapping("/queue")
    Queue queue() {
        var waiting = jdbc.sql("""
                select o.order_no, o.contact_name, coalesce(p.upi_amount, p.amount), p.utr, p.status, p.submitted_at, o.created_at
                  from payment p join orders o on o.id = p.order_id
                 where p.method = 'ONLINE' and p.status in ('CREATED','SUBMITTED') and o.status = 'PENDING_PAYMENT'
                 order by (p.status = 'SUBMITTED') desc, o.created_at
                """).query((rs, i) -> new Waiting(rs.getString(1), rs.getString(2), rs.getBigDecimal(3), rs.getString(4),
                rs.getString(5), rs.getObject(6, OffsetDateTime.class), rs.getObject(7, OffsetDateTime.class))).list();
        var alerts = jdbc.sql("select received_at, amount, utr, order_no, outcome from bank_alert order by id desc limit 30")
                .query((rs, i) -> new Alert(rs.getObject(1, OffsetDateTime.class), rs.getBigDecimal(2), rs.getString(3),
                        rs.getString(4), rs.getString(5))).list();
        return new Queue(waiting, alerts);
    }

    /** The owner has looked at the bank app. The amount typed must equal the amount this order was asked to pay. */
    @PostMapping("/{orderNo}/confirm")
    UpiService.Paid confirm(@PathVariable String orderNo, @RequestBody Confirm c) {
        var expected = jdbc.sql("""
                select coalesce(p.upi_amount, p.amount) from payment p join orders o on o.id = p.order_id
                 where o.order_no = :n and p.method = 'ONLINE' and p.status in ('CREATED','SUBMITTED')
                """).param("n", orderNo).query(BigDecimal.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "No open payment on this order"));
        if (c.receivedAmount() == null || c.receivedAmount().compareTo(expected) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The amount received must be exactly " + expected.toPlainString()
                    + ". If a different amount arrived, do not confirm: contact the customer.");
        }
        return upi.confirm(orderNo, "MANUAL", c.utr() != null && c.utr().matches("[0-9]{12}") ? c.utr() : null);
    }

    @PostMapping("/{orderNo}/reject")
    Map<String, String> reject(@PathVariable String orderNo) {
        upi.reject(orderNo);
        return Map.of("status", "CREATED");
    }

    /**
     * The bank statement as text or CSV. Without apply it only shows what matches. With apply it confirms the
     * EXACT matches (reference and amount both agree); amount-only lines are left for the owner to confirm.
     */
    @PostMapping(value = "/statement", consumes = {"text/plain", "text/csv"})
    StatementResult statement(@RequestBody String body, @RequestParam(defaultValue = "false") boolean apply) {
        if (body.length() > 2_000_000) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "The file is too large");
        var matches = BankMatcher.match(List.of(body.split("\\R")), upi.open());
        var confirmed = new ArrayList<String>();
        if (apply) {
            for (var m : matches) {
                if (!m.kind().equals("EXACT")) continue;
                try {
                    upi.confirm(m.orderNo(), "STATEMENT", m.utr());
                    confirmed.add(m.orderNo());
                } catch (ResponseStatusException | org.springframework.dao.DataAccessException ignored) { /* already confirmed, cancelled or reference used elsewhere: skip */ }
            }
        }
        return new StatementResult(matches, confirmed);
    }

    @GetMapping("/settings")
    UpiSettings getSettings() {
        return current();
    }

    private UpiSettings current() {
        return new UpiSettings(settings.upiId(), settings.upiName(), settings.cancelWindowHours(), settings.cancelFeePercent(), settings.cancelFeeMin());
    }

    @PutMapping("/settings")
    UpiSettings saveSettings(@RequestBody UpiSettings s) {
        var id = s.upiId() == null ? "" : s.upiId().strip();
        var name = s.payeeName() == null ? "" : s.payeeName().strip();
        if (!id.isEmpty() && !id.matches("[A-Za-z0-9._-]{2,64}@[A-Za-z][A-Za-z0-9]{1,30}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That does not look like a UPI ID. It looks like name@bank.");
        }
        if (name.length() > 60) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The name is too long");
        int hours = s.cancelWindowHours() == null ? settings.cancelWindowHours() : s.cancelWindowHours();
        var pct = s.cancelFeePercent() == null ? settings.cancelFeePercent() : s.cancelFeePercent();
        var min = s.cancelFeeMin() == null ? settings.cancelFeeMin() : s.cancelFeeMin();
        if (hours < 0 || hours > 720) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The cancellation window must be between 0 and 720 hours");
        if (pct.signum() < 0 || pct.compareTo(BigDecimal.valueOf(100)) > 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The cancellation charge percent must be between 0 and 100");
        if (min.signum() < 0 || min.compareTo(BigDecimal.valueOf(10000)) > 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The minimum cancellation charge must be between 0 and 10000");
        for (var kv : Map.of("upiId", id, "upiName", name, "cancelWindowHours", String.valueOf(hours),
                "cancelFeePercent", pct.stripTrailingZeros().toPlainString(), "cancelFeeMin", min.stripTrailingZeros().toPlainString()).entrySet()) {
            jdbc.sql("insert into shop_setting (key, value) values (:k, :v) on conflict (key) do update set value = excluded.value, updated_at = now()")
                    .param("k", kv.getKey()).param("v", kv.getValue()).update();
        }
        settings.refresh();
        audit.record("UPI_SETTINGS_CHANGED", "settings", null, Map.of("upiId", id, "cancelWindowHours", hours, "cancelFeePercent", pct.toPlainString(), "cancelFeeMin", min.toPlainString()));
        return current();
    }

    @GetMapping("/refunds")
    List<Refund> refunds(@RequestParam(defaultValue = "PENDING") String status) {
        return jdbc.sql("""
                select r.id, o.order_no, o.contact_name, o.contact_phone, r.amount, r.fee, r.status, r.reference, r.created_at, o.cancelled_by, r.kind
                  from refund_due r join orders o on o.id = r.order_id where r.status = :s order by r.created_at
                """).param("s", status.equals("DONE") ? "DONE" : "PENDING")
                .query((rs, i) -> new Refund(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBigDecimal(5), rs.getBigDecimal(6),
                        rs.getString(7), rs.getString(8), rs.getObject(9, OffsetDateTime.class), rs.getString(10), rs.getString(11))).list();
    }

    /** The owner has sent the money back by UPI. */
    @PostMapping("/refunds/{id}/done")
    Map<String, String> refundDone(@PathVariable long id, @RequestBody RefundDone d) {
        var ref = d.reference() == null ? "" : d.reference().strip();
        if (ref.length() > 40) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The reference is too long");
        int n = jdbc.sql("update refund_due set status = 'DONE', reference = :r, done_at = now() where id = :id and status = 'PENDING'")
                .param("r", ref.isEmpty() ? null : ref).param("id", id).update();
        if (n == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "This refund is already marked as sent");
        audit.record("REFUND_SENT", "refund", id, Map.of("reference", ref));
        return Map.of("status", "DONE");
    }
}

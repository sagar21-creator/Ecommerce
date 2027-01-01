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
    public record UpiSettings(String upiId, String payeeName) {}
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
        return new UpiSettings(settings.upiId(), settings.upiName());
    }

    @PutMapping("/settings")
    UpiSettings saveSettings(@RequestBody UpiSettings s) {
        var id = s.upiId() == null ? "" : s.upiId().strip();
        var name = s.payeeName() == null ? "" : s.payeeName().strip();
        if (!id.isEmpty() && !id.matches("[A-Za-z0-9._-]{2,64}@[A-Za-z][A-Za-z0-9]{1,30}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That does not look like a UPI ID. It looks like name@bank.");
        }
        if (name.length() > 60) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The name is too long");
        for (var kv : Map.of("upiId", id, "upiName", name).entrySet()) {
            jdbc.sql("insert into shop_setting (key, value) values (:k, :v) on conflict (key) do update set value = excluded.value, updated_at = now()")
                    .param("k", kv.getKey()).param("v", kv.getValue()).update();
        }
        settings.refresh();
        audit.record("UPI_SETTINGS_CHANGED", "settings", null, Map.of("upiId", id));
        return new UpiSettings(settings.upiId(), settings.upiName());
    }
}

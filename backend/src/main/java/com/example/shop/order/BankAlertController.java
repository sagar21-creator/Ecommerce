package com.example.shop.order;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Receives the bank's "amount credited" message, forwarded by an SMS forwarder or an email script.
 * Protected by a secret header; with no ALERT_SECRET set it does not exist. The message text is not stored.
 */
@RestController
public class BankAlertController {
    private static final Logger log = LoggerFactory.getLogger(BankAlertController.class);
    private final JdbcClient jdbc;
    private final UpiService upi;
    private final JsonMapper json;
    private final String secret;

    public BankAlertController(JdbcClient jdbc, UpiService upi, JsonMapper json, @Value("${app.alert-secret:}") String secret) {
        this.jdbc = jdbc;
        this.upi = upi;
        this.json = json;
        this.secret = secret;
    }

    @PostMapping("/api/hooks/bank-alert")
    Map<String, String> alert(@RequestBody String body, @RequestHeader(name = "X-Alert-Secret", required = false) String given) {
        if (secret.isBlank()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (given == null || !MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8), given.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        var text = text(body);
        if (text.length() > 2000) text = text.substring(0, 2000);
        if (!BankMatcher.isCredit(text)) return record(null, null, null, "IGNORED");
        BigDecimal amount = BankMatcher.alertAmount(text);
        String utr = BankMatcher.alertUtr(text);
        if (amount == null) return record(null, utr, null, "NO_AMOUNT");
        if (utr != null && jdbc.sql("select count(*) from bank_alert where utr = :u and outcome = 'CONFIRMED'").param("u", utr).query(Long.class).single() > 0) {
            return Map.of("outcome", "DUPLICATE");
        }
        var hits = upi.open().stream().filter(o -> o.expected().compareTo(amount) == 0).toList();
        if (hits.isEmpty()) {
            var late = jdbc.sql("""
                    select o.order_no from payment p join orders o on o.id = p.order_id
                     where coalesce(p.upi_amount, p.amount) = :a and p.status = 'FAILED' and o.status = 'CANCELLED'
                       and o.created_at > now() - interval '3 days' order by o.id desc limit 1
                    """).param("a", amount).query(String.class).optional().orElse(null);
            return record(amount, utr, late, late == null ? "NO_MATCH" : "LATE_PAYMENT");
        }
        if (hits.size() > 1) return record(amount, utr, null, "AMBIGUOUS");
        var hit = hits.get(0);
        // the same amount was also given to a payment that has since been cancelled: the money could belong to either
        boolean shared = jdbc.sql("""
                select count(*) > 0 from payment p join orders o on o.id = p.order_id
                 where coalesce(p.upi_amount, p.amount) = :a and p.status = 'FAILED' and o.order_no <> :no
                   and p.created_at > now() - make_interval(days => :days)
                """).param("a", amount).param("no", hit.orderNo()).param("days", UpiService.AMOUNT_COOLDOWN_DAYS).query(Boolean.class).single();
        if (shared) return record(amount, utr, hit.orderNo(), "AMBIGUOUS");
        if (hit.utr() != null && utr != null && !hit.utr().equals(utr)) return record(amount, utr, hit.orderNo(), "UTR_MISMATCH");
        try {
            upi.confirm(hit.orderNo(), "ALERT", utr);
            return record(amount, utr, hit.orderNo(), "CONFIRMED");
        } catch (ResponseStatusException | org.springframework.dao.DataAccessException e) {
            log.info("Bank alert for {} could not confirm: {}", hit.orderNo(), e.getMessage());
            return record(amount, utr, hit.orderNo(), "NOT_CONFIRMED");
        }
    }

    private String text(String body) {
        var t = body.strip();
        if (t.startsWith("{")) {
            try {
                var node = json.readValue(t, new tools.jackson.core.type.TypeReference<Map<String, Object>>() {});
                for (var key : new String[] {"text", "body", "message", "sms"}) {
                    if (node.get(key) instanceof String v) return v;
                }
            } catch (Exception ignored) { /* use the raw text */ }
        }
        return t;
    }

    private Map<String, String> record(BigDecimal amount, String utr, String orderNo, String outcome) {
        if (!outcome.equals("IGNORED")) {
            try {
                jdbc.sql("insert into bank_alert(amount, utr, order_no, outcome) values (:a, :u, :o, :out)")
                        .param("a", amount).param("u", utr).param("o", orderNo).param("out", outcome).update();
            } catch (org.springframework.dao.DuplicateKeyException ignored) { /* same reference twice */ }
        }
        return Map.of("outcome", outcome);
    }
}

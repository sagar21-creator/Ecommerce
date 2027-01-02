package com.example.shop.notify;

import jakarta.mail.internet.MimeMessage;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every 30 seconds: sends queued emails. A failed one is tried again later (after 1, 4, 9, 16 and 25 minutes), then given up on. */
@Component
public class MailOutbox {
    private static final Logger log = LoggerFactory.getLogger(MailOutbox.class);
    static final int MAX_ATTEMPTS = 6;
    private final JdbcClient jdbc;
    private final JavaMailSender sender;
    private final String from;

    public MailOutbox(JdbcClient jdbc, JavaMailSender sender, @Value("${app.mail-from}") String from) {
        this.jdbc = jdbc;
        this.sender = sender;
        this.from = from;
    }

    private record Queued(long id, String to, String subject, String text, String html, int attempts) {}

    @Scheduled(fixedDelay = 30_000, initialDelay = 20_000)
    public void dispatch() {
        // claimed one at a time so two app instances never send the same mail
        for (int i = 0; i < 20; i++) {
            var next = claim();
            if (next == null) return;
            try {
                MimeMessage m = sender.createMimeMessage();
                var h = new MimeMessageHelper(m, true, "UTF-8");
                h.setFrom(from);
                h.setTo(next.to());
                h.setSubject(next.subject());
                h.setText(next.text() == null ? "" : next.text(), next.html());
                sender.send(m);
                jdbc.sql("update email_outbox set status = 'SENT', sent_at = now(), text_body = null, html_body = null where id = :i").param("i", next.id()).update();
            } catch (Exception e) {
                String msg = String.valueOf(e.getMessage());
                if (msg.length() > 300) msg = msg.substring(0, 300);
                int attempts = next.attempts() + 1;
                boolean giveUp = attempts >= MAX_ATTEMPTS;
                log.warn("Email \"{}\" failed (attempt {}): {}", next.subject(), attempts, msg);
                jdbc.sql("""
                        update email_outbox set attempts = :a, last_error = :e,
                               status = case when :g then 'FAILED' else 'PENDING' end,
                               text_body = case when :g then null else text_body end, html_body = case when :g then null else html_body end,
                               next_attempt_at = now() + make_interval(mins => :a * :a) where id = :i
                        """).param("a", attempts).param("e", msg).param("g", giveUp).param("i", next.id()).update();
            }
        }
    }

    /** Takes the oldest due email and pushes its next attempt out, so a crash while sending cannot make it loop. */
    private Queued claim() {
        List<Queued> rows = jdbc.sql("""
                update email_outbox set next_attempt_at = now() + interval '5 minutes'
                 where id = (select id from email_outbox where status = 'PENDING' and next_attempt_at <= now()
                              order by id for update skip locked limit 1)
                returning id, to_addr, subject, text_body, html_body, attempts
                """).query((rs, n) -> new Queued(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getInt(6))).list();
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Old sent or given-up rows are not needed. */
    @Scheduled(cron = "0 30 3 * * *")
    public void cleanUp() {
        jdbc.sql("delete from email_outbox where status <> 'PENDING' and created_at < now() - interval '30 days'").update();
    }
}

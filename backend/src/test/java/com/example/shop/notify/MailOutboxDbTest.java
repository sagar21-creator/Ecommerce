package com.example.shop.notify;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** R-17: a queued email is never lost: it is either sent or kept for another try. Runs in CI against PostgreSQL. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class MailOutboxDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired Mailer mailer;
    @Autowired MailOutbox outbox;

    @Test
    void emailIsKeptUntilItIsSent() {
        mailer.send("outbox-r17@example.com", new EmailTemplates.Mail("Outbox test", "<p>html</p>", "plain text"));
        assertEquals(1, jdbc.sql("select count(*) from email_outbox where to_addr = 'outbox-r17@example.com'").query(Integer.class).single());
        outbox.dispatch();
        var row = jdbc.sql("select status || ':' || attempts || ':' || (text_body is null) from email_outbox where to_addr = 'outbox-r17@example.com'")
                .query(String.class).single();
        // no mail server in CI: the mail stays PENDING with one attempt and its text kept. With a server it would be SENT and cleared.
        assertTrue(row.equals("PENDING:1:false") || row.equals("PENDING:0:false") || row.equals("SENT:0:true"), row);
    }
}

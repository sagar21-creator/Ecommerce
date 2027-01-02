package com.example.shop.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Queues an email. {@link MailOutbox} sends it and tries again if the mail server is down, so an email is not lost
 * when sending fails. A failure to queue is logged and never breaks the order or request that caused it.
 */
@Component
public class Mailer {
    private static final Logger log = LoggerFactory.getLogger(Mailer.class);
    private final JdbcClient jdbc;

    public Mailer(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void send(String to, EmailTemplates.Mail mail) {
        try {
            jdbc.sql("insert into email_outbox(to_addr, subject, text_body, html_body) values (:t, :s, :x, :h)")
                    .param("t", to).param("s", mail.subject()).param("x", mail.text()).param("h", mail.html()).update();
        } catch (Exception e) {
            log.warn("Could not queue \"{}\" email: {}", mail.subject(), e.getMessage());
        }
    }
}

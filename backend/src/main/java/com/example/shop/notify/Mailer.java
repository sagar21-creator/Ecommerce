package com.example.shop.notify;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Sends email in the background. A failure is logged and never breaks the order or request that caused it. */
@Component
public class Mailer {
    private static final Logger log = LoggerFactory.getLogger(Mailer.class);
    private final JavaMailSender sender;
    private final String from;

    public Mailer(JavaMailSender sender, @Value("${app.mail-from}") String from) {
        this.sender = sender;
        this.from = from;
    }

    @Async
    public void send(String to, EmailTemplates.Mail mail) {
        try {
            MimeMessage m = sender.createMimeMessage();
            var h = new MimeMessageHelper(m, true, "UTF-8");
            h.setFrom(from);
            h.setTo(to);
            h.setSubject(mail.subject());
            h.setText(mail.text(), mail.html());
            sender.send(m);
        } catch (Exception e) {
            log.warn("Could not send \"{}\" email: {}", mail.subject(), e.getMessage());
        }
    }
}

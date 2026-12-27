package com.example.shop.notify;

import com.example.shop.ShopProperties;
import com.example.shop.admin.OrderStatusChanged;
import com.example.shop.order.OrderTokens;
import com.example.shop.returns.ReturnEvents;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends the customer an email when the shop moves their order along. Runs after the change is saved. */
@Component
public class OrderEmails {
    private static final Logger log = LoggerFactory.getLogger(OrderEmails.class);
    private final JdbcClient jdbc;
    private final Mailer mailer;
    private final TrackingProperties tracking;
    private final ShopProperties shop;
    private final String appUrl, secret, support;
    private final int windowDays;

    public OrderEmails(JdbcClient jdbc, Mailer mailer, TrackingProperties tracking, ShopProperties shop,
                       @Value("${app.url}") String appUrl, @Value("${app.order-secret}") String secret,
                       @Value("${app.support-email:}") String support, @Value("${app.return-window-days:3}") int windowDays) {
        this.jdbc = jdbc;
        this.mailer = mailer;
        this.tracking = tracking;
        this.shop = shop;
        this.appUrl = appUrl;
        this.secret = secret;
        this.support = support;
        this.windowDays = windowDays;
    }

    private record Head(long id, String name, String email, String pickupCode, BigDecimal total, BigDecimal cod) {}

    String link(String orderNo) {
        return appUrl + "/orders/" + orderNo + "?t=" + OrderTokens.sign(secret, orderNo);
    }

    private record Who(String name, String email) {}

    private Who who(String orderNo) {
        return jdbc.sql("select contact_name, contact_email from orders where order_no = :n").param("n", orderNo)
                .query((rs, i) -> new Who(rs.getString(1), rs.getString(2))).optional().orElse(null);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onReturnRequested(ReturnEvents.Requested e) {
        try {
            var w = who(e.orderNo());
            if (w != null) mailer.send(w.email(), EmailTemplates.returnReceived(w.name(), e.orderNo(), link(e.orderNo()), support));
        } catch (Exception ex) {
            log.warn("Return email for {} failed: {}", e.orderNo(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onReturnDecided(ReturnEvents.Decided e) {
        try {
            var w = who(e.orderNo());
            if (w != null) mailer.send(w.email(), EmailTemplates.returnDecision(w.name(), e.orderNo(), e.itemTitle(), e.decision(), e.adminNote(), link(e.orderNo()), support));
        } catch (Exception ex) {
            log.warn("Return email for {} failed: {}", e.orderNo(), ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onStatus(OrderStatusChanged e) {
        try {
            var h = jdbc.sql("select id, contact_name, contact_email, pickup_code, total, cod_amount from orders where order_no = :n")
                    .param("n", e.orderNo())
                    .query((rs, i) -> new Head(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBigDecimal(5), rs.getBigDecimal(6)))
                    .optional().orElse(null);
            if (h == null) return;
            var link = link(e.orderNo());
            switch (e.to()) {
                case "PLACED" -> {
                    List<EmailTemplates.Line> items = jdbc.sql("select title, quantity, unit_price from order_item where order_id = :id order by id")
                            .param("id", h.id())
                            .query((rs, i) -> new EmailTemplates.Line(rs.getString(1), rs.getInt(2), rs.getBigDecimal(3))).list();
                    mailer.send(h.email(), EmailTemplates.orderConfirmed(h.name(), e.orderNo(), items, h.total(), h.cod(), link, support));
                }
                case "SHIPPED" -> {
                    var s = jdbc.sql("select courier, tracking_no from shipment where order_id = :id order by id desc limit 1")
                            .param("id", h.id()).query((rs, i) -> new String[] {rs.getString(1), rs.getString(2)}).optional().orElse(null);
                    if (s != null) {
                        mailer.send(h.email(), EmailTemplates.shipped(h.name(), e.orderNo(), s[0], s[1],
                                TrackingLinks.url(tracking.urls(), s[0], s[1]), link, support));
                    }
                }
                case "READY_FOR_PICKUP" -> mailer.send(h.email(), EmailTemplates.readyForPickup(h.name(), e.orderNo(),
                        h.pickupCode() == null ? "" : h.pickupCode(), shop.pickup() == null ? "" : shop.pickup().address(), link, support));
                case "DELIVERED" -> mailer.send(h.email(), EmailTemplates.delivered(h.name(), e.orderNo(), windowDays, link, support));
                case "CANCELLED" -> mailer.send(h.email(), EmailTemplates.cancelled(h.name(), e.orderNo(), support));
                default -> { }
            }
        } catch (Exception ex) {
            log.warn("Order email for {} failed: {}", e.orderNo(), ex.getMessage());
        }
    }
}

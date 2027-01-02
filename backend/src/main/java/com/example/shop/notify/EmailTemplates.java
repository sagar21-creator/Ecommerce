package com.example.shop.notify;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/** Plain, readable emails. Pure functions, so they can be tested without a mail server. */
public final class EmailTemplates {
    private EmailTemplates() {}

    public record Mail(String subject, String html, String text) {}
    public record Line(String title, int quantity, BigDecimal unitPrice) {}

    static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    static String rupees(BigDecimal v) {
        var f = NumberFormat.getCurrencyInstance(Locale.of("en", "IN"));
        f.setMaximumFractionDigits(v.stripTrailingZeros().scale() <= 0 ? 0 : 2);
        return "Rs. " + f.format(v).replaceAll("[^0-9.,]", "");
    }

    private static String plain(String html) {
        return html.replaceAll("(?i)<br\\s*/?>|</p>|</tr>|</h1>|</div>", "\n").replaceAll("<a [^>]*href=\"([^\"]*)\"[^>]*>([^<]*)</a>", "$2 ($1)")
                .replaceAll("<[^>]+>", "").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replaceAll("\n{3,}", "\n\n").strip();
    }

    private static Mail wrap(String subject, String heading, String body, String support) {
        var foot = support == null || support.isBlank() ? "" : "<p style=\"color:#777;font-size:13px\">Questions? Write to " + esc(support) + ".</p>";
        var html = "<div style=\"font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#141414\">"
                + "<div style=\"background:#141414;color:#fff;padding:16px 20px;font-size:20px;font-weight:bold\">MyShop</div>"
                + "<div style=\"padding:20px\"><h1 style=\"font-size:20px;margin:0 0 12px\">" + esc(heading) + "</h1>" + body + foot + "</div></div>";
        return new Mail(subject, html, plain(html));
    }

    private static String button(String url, String label) {
        return "<p><a href=\"" + esc(url) + "\" style=\"background:#141414;color:#fff;padding:12px 20px;border-radius:6px;text-decoration:none;display:inline-block\">" + esc(label) + "</a></p>";
    }

    private static String lines(List<Line> items) {
        var sb = new StringBuilder("<table style=\"width:100%;border-collapse:collapse;font-size:14px\">");
        for (var l : items) {
            sb.append("<tr><td style=\"padding:6px 0;border-bottom:1px solid #eee\">").append(esc(l.title())).append(" × ").append(l.quantity())
                    .append("</td><td style=\"text-align:right;border-bottom:1px solid #eee\">").append(rupees(l.unitPrice().multiply(BigDecimal.valueOf(l.quantity())))).append("</td></tr>");
        }
        return sb.append("</table>").toString();
    }

    public static Mail orderConfirmed(String name, String orderNo, List<Line> items, BigDecimal total, BigDecimal payOnDelivery, String link, String support) {
        var cod = payOnDelivery.signum() > 0 ? "<p>You pay <b>" + rupees(payOnDelivery) + "</b> in cash when the parcel arrives.</p>" : "";
        return wrap("Order " + orderNo + " confirmed", "Thank you, " + name.split(" ")[0] + "!",
                "<p>We have your order <b>" + esc(orderNo) + "</b> and will pack it soon.</p>" + lines(items)
                        + "<p><b>Total " + rupees(total) + "</b></p>" + cod + button(link, "View your order"), support);
    }

    public static Mail shipped(String name, String orderNo, String courier, String trackingNo, String trackUrl, String link, String support) {
        var track = "<p>Courier: <b>" + esc(courier) + "</b><br>Tracking number: <b>" + esc(trackingNo) + "</b></p>"
                + (trackUrl != null ? button(trackUrl, "Track your parcel") : "");
        return wrap("Order " + orderNo + " is on its way", "Your order has shipped",
                "<p>Hi " + esc(name.split(" ")[0]) + ", your order <b>" + esc(orderNo) + "</b> has been handed to the courier.</p>" + track
                        + "<p>When it arrives, please record a short video while opening the parcel. It helps us sort out any problem quickly.</p>"
                        + button(link, "View your order"), support);
    }

    public static Mail readyForPickup(String name, String orderNo, String pickupCode, String address, String link, String support) {
        return wrap("Order " + orderNo + " is ready for pickup", "Ready for pickup",
                "<p>Hi " + esc(name.split(" ")[0]) + ", your order <b>" + esc(orderNo) + "</b> is ready.</p><p>Pickup code: <b style=\"font-size:20px\">"
                        + esc(pickupCode) + "</b><br>Address: " + esc(address) + "</p>" + button(link, "View your order"), support);
    }

    public static Mail delivered(String name, String orderNo, int windowDays, String link, String support) {
        return wrap("Order " + orderNo + " delivered", "Delivered",
                "<p>Hi " + esc(name.split(" ")[0]) + ", your order <b>" + esc(orderNo) + "</b> is marked as delivered.</p>"
                        + "<p>If an item is damaged, expired or not as shown on our site, you can ask for a return within " + windowDays
                        + " days from your order page. A video of you opening the parcel helps.</p>" + button(link, "View your order"), support);
    }

    public static Mail cancelled(String name, String orderNo, String support) {
        return wrap("Order " + orderNo + " cancelled", "Order cancelled",
                "<p>Hi " + esc(name.split(" ")[0]) + ", your order <b>" + esc(orderNo) + "</b> has been cancelled.</p>"
                        + "<p>If you already paid anything, we will refund it to the way you paid. Write to us if you have any question.</p>", support);
    }

    public static Mail returnReceived(String name, String orderNo, String link, String support) {
        return wrap("We got your return request for " + orderNo, "Return request received",
                "<p>Hi " + esc(name.split(" ")[0]) + ", we received your request for order <b>" + esc(orderNo) + "</b> and will review it soon.</p>" + button(link, "View your order"), support);
    }

    public static Mail returnDecision(String name, String orderNo, String itemTitle, String decision, String note, String link, String support) {
        var what = switch (decision) {
            case "APPROVED" -> "approved. We will arrange the refund or replacement and contact you";
            case "REJECTED" -> "not approved";
            default -> "approved for a refund. We will send it back to you by UPI or bank transfer and let you know once it is sent";
        };
        var word = switch (decision) { case "APPROVED" -> "approved"; case "REJECTED" -> "not approved"; default -> "approved for refund"; };
        return wrap("Update on your return for " + orderNo, "Your return request was " + word,
                "<p>Hi " + esc(name.split(" ")[0]) + ", your request for <b>" + esc(itemTitle) + "</b> (order " + esc(orderNo) + ") was " + esc(what) + ".</p>"
                        + (note == null || note.isBlank() ? "" : "<p>Note from the shop: " + esc(note) + "</p>") + button(link, "View your order"), support);
    }

    public static Mail verifyEmail(String name, String link, String support) {
        return wrap("Confirm your email address", "Confirm your email",
                "<p>Hi " + esc(name.split(" ")[0]) + ", please confirm that this is your email address. The link works for 2 days.</p>" + button(link, "Confirm email"), support);
    }

    public static Mail passwordReset(String name, String link, String support) {
        return wrap("Reset your password", "Reset your password",
                "<p>Hi " + esc(name.split(" ")[0]) + ", use this link to choose a new password. It works for 1 hour and only once.</p>" + button(link, "Choose a new password")
                        + "<p style=\"color:#777;font-size:13px\">If you did not ask for this, you can ignore this email. Your password stays the same.</p>", support);
    }
}

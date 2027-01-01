package com.example.shop.order;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Pure matching logic, kept apart from the database so it can be tested on its own. */
public final class BankMatcher {
    private BankMatcher() {}

    public record Line(String text, List<String> utrs, List<BigDecimal> amounts) {}
    public record Match(String orderNo, BigDecimal amount, String utr, String kind) {}   // kind: EXACT or AMOUNT_ONLY

    private static final Pattern UTR = Pattern.compile("(?<![0-9])[0-9]{12}(?![0-9])");
    private static final Pattern AMOUNT = Pattern.compile("(?<![0-9.])[0-9][0-9,]*\\.[0-9]{2}(?![0-9])");

    public static Line parse(String text) {
        var utrs = new ArrayList<String>();
        var m = UTR.matcher(text);
        while (m.find()) utrs.add(m.group());
        var amounts = new ArrayList<BigDecimal>();
        var a = AMOUNT.matcher(text);
        while (a.find()) {
            // "1,499.37" is one number in a statement but two columns in a CSV row: accept both readings
            amounts.add(new BigDecimal(a.group().replace(",", "")));
            var parts = a.group().split(",");
            if (parts.length > 1) amounts.add(new BigDecimal(parts[parts.length - 1]));
        }
        return new Line(text, utrs, amounts);
    }

    /** EXACT: our payment has this reference and this amount. AMOUNT_ONLY: the amount matches one waiting order and no other reference is on the line. */
    public static List<Match> match(List<String> lines, List<UpiService.Open> open) {
        var out = new ArrayList<Match>();
        var used = new ArrayList<String>();
        for (var raw : lines) {
            if (raw.isBlank() || isDebit(raw)) continue;      // money that left the account never pays an order
            var line = parse(raw);
            for (var o : open) {
                if (used.contains(o.orderNo())) continue;
                boolean amountOk = line.amounts().stream().anyMatch(x -> x.compareTo(o.expected()) == 0);
                if (!amountOk) continue;
                if (o.utr() != null && line.utrs().contains(o.utr())) {
                    out.add(new Match(o.orderNo(), o.expected(), o.utr(), "EXACT"));
                    used.add(o.orderNo());
                } else if (o.utr() == null && line.utrs().size() <= 1) {
                    out.add(new Match(o.orderNo(), o.expected(), line.utrs().isEmpty() ? null : line.utrs().get(0), "AMOUNT_ONLY"));
                    used.add(o.orderNo());
                }
            }
        }
        return out;
    }

    private static final Pattern DEBIT = Pattern.compile("(?i)(?<![a-z])(dr|debit|debited|withdrawal|withdrawn|wdl|paid to|sent to)(?![a-z])");

    /** A statement line for money that went out (DR, debit, withdrawal ...). */
    public static boolean isDebit(String line) {
        return DEBIT.matcher(line).find();
    }

    /** First rupee amount after Rs / INR / the rupee sign in a bank message. */
    public static BigDecimal alertAmount(String text) {
        var m = Pattern.compile("(?i)(?:rs\\.?|inr|\u20b9)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)").matcher(text);
        if (!m.find()) return null;
        return new BigDecimal(m.group(1).replace(",", "")).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public static String alertUtr(String text) {
        var m = UTR.matcher(text);
        return m.find() ? m.group() : null;
    }

    public static boolean isCredit(String text) {
        return Pattern.compile("(?i)\\b(credited|received|deposited|cr)\\b").matcher(text).find()
                && !Pattern.compile("(?i)\\b(debited|withdrawn|sent|paid to)\\b").matcher(text).find();
    }
}

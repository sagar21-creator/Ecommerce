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

    /**
     * EXACT: our payment has this reference and this amount. AMOUNT_ONLY: the amount matches one waiting order and no other
     * reference is on the line. A line pays at most one order: if several orders fit the same line (a balance column can
     * equal another order's amount) nothing is matched and the owner decides by hand. An order is matched once.
     */
    public static List<Match> match(List<String> lines, List<UpiService.Open> open) {
        var out = new ArrayList<Match>();
        var used = new ArrayList<String>();
        for (var raw : lines) {
            if (raw.isBlank() || isDebit(raw)) continue;      // money that left the account never pays an order
            var line = parse(raw);
            var exact = new ArrayList<Match>();
            var weak = new ArrayList<Match>();
            for (var o : open) {
                if (used.contains(o.orderNo())) continue;
                if (line.amounts().stream().noneMatch(x -> x.compareTo(o.expected()) == 0)) continue;
                if (o.utr() != null && line.utrs().contains(o.utr())) {
                    exact.add(new Match(o.orderNo(), o.expected(), o.utr(), "EXACT"));
                } else if (o.utr() == null && line.utrs().size() <= 1) {
                    var found = line.utrs().stream().filter(u -> !looksLikePhone(u)).findFirst().orElse(null);
                    weak.add(new Match(o.orderNo(), o.expected(), found, "AMOUNT_ONLY"));
                }
            }
            var pick = !exact.isEmpty() ? exact : weak;
            if (pick.size() == 1) {
                out.add(pick.get(0));
                used.add(pick.get(0).orderNo());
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

    private static final Pattern LABELLED_UTR = Pattern.compile(
            "(?i)\\b(?:utr|rrn|ref(?:erence)?(?:\\s*(?:no|number|id|num))?|txn(?:\\s*(?:id|no))?)\\b[\\s.:#/-]*([0-9]{12})(?![0-9])");

    /** The UTR of a bank alert. Only a 12 digit number that carries a label (UTR, RRN, Ref No ...) counts. */
    public static String alertUtr(String text) {
        var m = LABELLED_UTR.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    /** Indian mobile number with the country code (91 and ten digits): twelve digits, but not a bank reference. */
    public static boolean looksLikePhone(String twelveDigits) {
        return twelveDigits.matches("91[6-9][0-9]{9}");
    }

    public static boolean isCredit(String text) {
        return Pattern.compile("(?i)\\b(credited|received|deposited|cr)\\b").matcher(text).find()
                && !Pattern.compile("(?i)\\b(debited|withdrawn|sent|paid to)\\b").matcher(text).find();
    }
}

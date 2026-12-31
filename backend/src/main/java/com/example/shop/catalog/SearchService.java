package com.example.shop.catalog;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Search that forgives how people really type: plurals, apostrophes ("loreal"), words run together ("facewash"),
 * other words for the same thing, one or two wrong letters, and a price said in words ("serum under 500").
 * It works on a copy of the product list kept in memory and refreshed every minute, so a search costs no database query.
 */
@Service
public class SearchService {
    record Doc(long id, String categoryHandle, String brand, Set<String> title, Set<String> other, String compact, BigDecimal minPrice) {}
    public record Result(List<Long> ids, boolean priceFiltered) {}

    private static final long TTL_MS = 60_000;
    private static final Pattern MAX = Pattern.compile("(?:under|below|less than|upto|up to|within|max|maximum)\\s*(?:rs\\.?|inr|₹)?\\s*([\\d,]+)|([\\d,]+)\\s*(?:ke andar|ke ander|tak|se kam)");
    private static final Pattern MIN = Pattern.compile("(?:above|over|more than|from|min|minimum)\\s*(?:rs\\.?|inr|₹)?\\s*([\\d,]+)");
    // other words people use for the same thing (both directions are tried)
    private static final Map<String, List<String>> SAME = Map.ofEntries(
            Map.entry("facewash", List.of("cleanser", "wash")), Map.entry("cleanser", List.of("facewash", "wash")),
            Map.entry("moisturizer", List.of("moisturiser", "cream", "lotion")), Map.entry("moisturiser", List.of("moisturizer", "cream", "lotion")),
            Map.entry("sunscreen", List.of("sun", "spf", "sunblock")), Map.entry("sunblock", List.of("sunscreen", "sun", "spf")),
            Map.entry("spf", List.of("sun", "sunscreen")), Map.entry("vitamin", List.of("vit", "multivitamin")),
            Map.entry("multivitamin", List.of("vitamin")), Map.entry("shampoo", List.of("hair")), Map.entry("conditioner", List.of("hair")),
            Map.entry("lotion", List.of("moisturiser", "cream")), Map.entry("vitc", List.of("vitamin")));

    private final JdbcClient jdbc;
    private volatile List<Doc> docs = List.of();
    private volatile long loadedAt = 0;

    public SearchService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private List<Doc> docs() {
        if (System.currentTimeMillis() - loadedAt > TTL_MS) {
            docs = jdbc.sql("""
                    select p.id, c.handle, p.brand, p.title, c.name,
                           p.description || ' ' || coalesce(p.features::text, '') || ' ' || coalesce(p.specifications::text, ''),
                           coalesce((select min(v.price) from variant v where v.product_id = p.id and v.active), 0)
                      from product p join category c on c.id = p.category_id where p.status = 'ACTIVE'
                    """).query((rs, i) -> {
                String title = rs.getString(4);
                var t = words(title);
                var o = words(nz(rs.getString(3)) + " " + rs.getString(5) + " " + nz(rs.getString(6)));
                return new Doc(rs.getLong(1), rs.getString(2), nz(rs.getString(3)), t, o, norm(title).replace(" ", ""), rs.getBigDecimal(7));
            }).list();
            loadedAt = System.currentTimeMillis();
        }
        return docs;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace("'", "").replace("’", "").replaceAll("[^a-z0-9₹ ]+", " ").replaceAll("\\s+", " ").trim();
    }

    private static String stem(String w) {
        return w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") ? w.substring(0, w.length() - 1) : w;
    }

    static Set<String> words(String s) {
        Set<String> out = new HashSet<>();
        for (String w : norm(s).split(" ")) if (!w.isBlank()) { out.add(w); out.add(stem(w)); }
        return out;
    }

    private static int number(String s) {
        try { return Integer.parseInt(s.replace(",", "")); } catch (NumberFormatException e) { return 0; }
    }

    static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++)
                cur[j] = Math.min(Math.min(cur[j - 1], prev[j]) + 1, prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    /** How well one word matches a set of words: 3 exact, 2 starts with, 1 a near spelling, 0 not at all. */
    private static double match(String tok, Set<String> ws) {
        if (ws.contains(tok)) return 3;
        double best = 0;
        for (String w : ws) {
            if (tok.length() >= 2 && w.startsWith(tok)) best = Math.max(best, 2);
            else if (tok.length() >= 4 && Math.abs(w.length() - tok.length()) <= 2 && distance(tok, w) <= (tok.length() >= 6 ? 2 : 1)) best = Math.max(best, 1);
        }
        return best;
    }

    private static double score(Doc d, String tok) {
        List<String> tries = new ArrayList<>(List.of(tok));
        tries.addAll(SAME.getOrDefault(tok, List.of()));
        double best = 0;
        for (int k = 0; k < tries.size(); k++) {
            String t = tries.get(k);
            double w = k == 0 ? 1 : 0.8;
            best = Math.max(best, w * Math.max(match(t, d.title()) * 2, match(t, d.other())));
            if (t.length() >= 5 && d.compact().contains(t)) best = Math.max(best, w * 3); // "facewash" inside "face wash"
        }
        return best;
    }

    /** Product ids, best match first. With no words left after the price part, everything in the price range, cheapest first. */
    public Result find(String query, String category, String brand) {
        String q = norm(query);
        BigDecimal max = null, min = null;
        Matcher m = MAX.matcher(q);
        if (m.find()) { max = BigDecimal.valueOf(number(m.group(1) != null ? m.group(1) : m.group(2))); q = (q.substring(0, m.start()) + " " + q.substring(m.end())).trim(); }
        m = MIN.matcher(q);
        if (m.find()) { min = BigDecimal.valueOf(number(m.group(1))); q = (q.substring(0, m.start()) + " " + q.substring(m.end())).trim(); }
        List<String> toks = Arrays.stream(q.replace("₹", " ").split(" ")).filter((w) -> !w.isBlank() && !w.matches("\\d+") && !Set.of("for", "the", "and", "of", "in", "a", "rs", "inr").contains(w)).map(SearchService::stem).toList();
        boolean priced = max != null || min != null;
        final BigDecimal hi = max, lo = min;

        record Hit(Doc d, double s) {}
        List<Hit> hits = new ArrayList<>();
        for (Doc d : docs()) {
            if (!category.isBlank() && !category.equals(d.categoryHandle())) continue;
            if (!brand.isBlank() && !brand.equals(d.brand())) continue;
            if (hi != null && (d.minPrice().signum() == 0 || d.minPrice().compareTo(hi) > 0)) continue;
            if (lo != null && d.minPrice().compareTo(lo) < 0) continue;
            double total = 0;
            boolean ok = true;
            for (String t : toks) {
                double s = score(d, t);
                if (s == 0) { ok = false; break; }
                total += s;
            }
            if (ok) hits.add(new Hit(d, total));
        }
        Comparator<Hit> order = toks.isEmpty()
                ? Comparator.comparing((Hit h) -> h.d().minPrice()).thenComparingLong(h -> h.d().id())
                : Comparator.comparingDouble((Hit h) -> -h.s()).thenComparingLong(h -> h.d().id());
        return new Result(hits.stream().sorted(order).map(h -> h.d().id()).toList(), priced);
    }
}

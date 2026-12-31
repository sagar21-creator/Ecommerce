package com.example.shop.catalog;

import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * The "Shop by ingredient / concern / price" shelves, built from the shop's own product data. Each entry is a search;
 * it is shown only when the search finds at least one real product. Counts and pictures come from those products.
 */
@Service
public class ShelfService {
    public record Entry(String label, String q, int count, String image) {}
    public record Shelves(List<Entry> ingredients, List<Entry> concerns, List<Entry> prices) {}

    private static final long TTL_MS = 60_000;
    private static final String[][] INGREDIENTS = {
            {"Niacinamide", "niacinamide"}, {"Vitamin C", "vitamin c"}, {"Hyaluronic acid", "hyaluronic"}, {"Retinol", "retinol"},
            {"Ceramides", "ceramide"}, {"Salicylic acid", "salicylic"}, {"Glycolic acid", "glycolic"}, {"Peptides", "peptide"},
            {"Shea butter", "shea"}, {"Aloe vera", "aloe"}, {"Vitamin E", "vitamin e"}, {"Vitamin D", "vitamin d"},
            {"Zinc", "zinc"}, {"Magnesium", "magnesium"}, {"Omega 3", "omega"}, {"Probiotics", "probiotic"}, {"Collagen", "collagen"}, {"Biotin", "biotin"}};
    private static final String[][] CONCERNS = {
            {"Dry skin", "dry skin"}, {"Oily skin", "oily"}, {"Acne", "acne"}, {"Dark spots", "dark spots"}, {"Dullness", "brightening"},
            {"Sensitive skin", "sensitive"}, {"Sun protection", "spf"}, {"Anti-ageing", "wrinkle"}, {"Hair fall", "hair fall"},
            {"Dandruff", "dandruff"}, {"Immunity", "immunity"}, {"Bone and joint", "joint"}};
    private static final int[] PRICES = {499, 999, 1499, 1999};

    private final SearchService search;
    private final JdbcClient jdbc;
    private volatile Shelves cache;
    private volatile long builtAt = 0;

    public ShelfService(SearchService search, JdbcClient jdbc) {
        this.search = search;
        this.jdbc = jdbc;
    }

    public Shelves get() {
        if (cache == null || System.currentTimeMillis() - builtAt > TTL_MS) {
            var prices = new ArrayList<Entry>();
            for (int p : PRICES) {
                var e = entry("Under ₹" + String.format("%,d", p), "under " + p);
                if (e != null) prices.add(e);
            }
            cache = new Shelves(entries(INGREDIENTS), entries(CONCERNS), prices);
            builtAt = System.currentTimeMillis();
        }
        return cache;
    }

    private List<Entry> entries(String[][] list) {
        var out = new ArrayList<Entry>();
        for (String[] l : list) {
            var e = entry(l[0], l[1]);
            if (e != null) out.add(e);
        }
        return out;
    }

    private Entry entry(String label, String q) {
        var ids = search.find(q, "", "").ids();
        if (ids.isEmpty()) return null;
        String image = null;
        for (long id : ids.stream().limit(6).toList()) {
            image = jdbc.sql("select url from product_image where product_id = :p order by position limit 1").param("p", id).query(String.class).optional().orElse(null);
            if (image != null) break;
        }
        return new Entry(label, q, ids.size(), image);
    }
}

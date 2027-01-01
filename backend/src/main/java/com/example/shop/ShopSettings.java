package com.example.shop;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * The shop's live business settings. Values saved in the admin panel (table shop_setting) win over application.yml.
 * Read through a short in-memory cache so every request does not hit the database; a save refreshes it at once.
 */
@Service
public class ShopSettings {
    private static final long TTL_MS = 15_000;

    private final JdbcClient jdbc;
    private final ShopProperties defaults;
    private volatile Map<String, String> cache = Map.of();
    private volatile long loadedAt = 0;

    public ShopSettings(JdbcClient jdbc, ShopProperties defaults) {
        this.jdbc = jdbc;
        this.defaults = defaults;
    }

    private Map<String, String> saved() {
        if (System.currentTimeMillis() - loadedAt > TTL_MS) {
            Map<String, String> m = new HashMap<>();
            jdbc.sql("select key, value from shop_setting").query((rs, i) -> { m.put(rs.getString(1), rs.getString(2)); return 0; }).list();
            cache = Map.copyOf(m);
            loadedAt = System.currentTimeMillis();
        }
        return cache;
    }

    public void refresh() {
        loadedAt = 0;
    }

    public BigDecimal freeShippingAbove() {
        String v = saved().get("freeShippingAbove");
        return v == null ? defaults.freeShippingAbove() : new BigDecimal(v);
    }

    public BigDecimal shippingFee() {
        String v = saved().get("shippingFee");
        return v == null ? defaults.shippingFee() : new BigDecimal(v);
    }

    /** Empty list means courier to every state. */
    public List<String> allowedStates() {
        String v = saved().get("allowedStates");
        if (v == null) return defaults.allowedStates();
        return Arrays.stream(v.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public ShopProperties.Cod cod() {
        var d = defaults.cod();
        var s = saved();
        return new ShopProperties.Cod(
                s.containsKey("codEnabled") ? Boolean.parseBoolean(s.get("codEnabled")) : d.enabled(),
                s.containsKey("codMinPrepaidPercent") ? Integer.parseInt(s.get("codMinPrepaidPercent")) : d.minPrepaidPercent(),
                s.containsKey("codMaxOrder") ? new BigDecimal(s.get("codMaxOrder")) : d.maxOrder());
    }

    public ShopProperties.Pickup pickup() {
        String v = saved().get("pickupAddress");
        return v == null ? defaults.pickup() : new ShopProperties.Pickup(v);
    }

    /** The UPI ID the shop is paid on (for example shop@okbank). Empty means UPI payment is switched off. */
    public String upiId() {
        String v = saved().get("upiId");
        return v == null ? "" : v;
    }

    public String upiName() {
        String v = saved().get("upiName");
        return v == null ? "" : v;
    }

    /** Hours after ordering in which a customer may cancel an order that is not packed yet. */
    public int cancelWindowHours() {
        String v = saved().get("cancelWindowHours");
        return v == null ? 24 : Integer.parseInt(v);
    }

    /** Charge kept when a customer cancels a paid order: the larger of this percent of what was paid and the minimum. */
    public BigDecimal cancelFeePercent() {
        String v = saved().get("cancelFeePercent");
        return v == null ? BigDecimal.ZERO : new BigDecimal(v);
    }

    public BigDecimal cancelFeeMin() {
        String v = saved().get("cancelFeeMin");
        return v == null ? BigDecimal.ZERO : new BigDecimal(v);
    }
}

package com.example.shop.admin;

import com.example.shop.ShopSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/** Owner edits delivery and COD rules. GET /api/shop is public (the storefront shows these numbers). */
@RestController
public class SettingsController {
    public record Settings(BigDecimal freeShippingAbove, BigDecimal shippingFee, List<String> allowedStates,
                           boolean codEnabled, int codMinPrepaidPercent, BigDecimal codMaxOrder, String pickupAddress) {}
    public record Form(@NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal freeShippingAbove,
                       @NotNull @DecimalMin("0") @DecimalMax("10000") BigDecimal shippingFee,
                       @NotNull @Size(max = 40) List<@NotBlank @Size(max = 40) String> allowedStates,
                       boolean codEnabled, @Min(0) @Max(100) int codMinPrepaidPercent,
                       @NotNull @DecimalMin("0") @DecimalMax("1000000") BigDecimal codMaxOrder,
                       @NotBlank @Size(max = 300) String pickupAddress) {}
    public record Public(BigDecimal freeShippingAbove, BigDecimal shippingFee, List<String> allowedStates, boolean codEnabled,
                         int codMinPrepaidPercent, BigDecimal codMaxOrder,
                         int cancelWindowHours, BigDecimal cancelFeePercent, BigDecimal cancelFeeMin) {}

    private final ShopSettings settings;
    private final JdbcClient jdbc;
    private final AuditLog audit;

    public SettingsController(ShopSettings settings, JdbcClient jdbc, AuditLog audit) {
        this.audit = audit;
        this.settings = settings;
        this.jdbc = jdbc;
    }

    private Settings current() {
        var c = settings.cod();
        return new Settings(settings.freeShippingAbove(), settings.shippingFee(), settings.allowedStates(), c.enabled(),
                c.minPrepaidPercent(), c.maxOrder(), settings.pickup().address());
    }

    @GetMapping("/api/shop")
    public Public shop() {
        var c = settings.cod();
        return new Public(settings.freeShippingAbove(), settings.shippingFee(), settings.allowedStates(), c.enabled(), c.minPrepaidPercent(), c.maxOrder(),
                settings.cancelWindowHours(), settings.cancelFeePercent(), settings.cancelFeeMin());
    }

    @GetMapping("/api/admin/settings")
    public Settings get() {
        return current();
    }

    @PutMapping("/api/admin/settings")
    public Settings save(@Valid @RequestBody Form f) {
        var before = current();
        put("freeShippingAbove", f.freeShippingAbove().toPlainString());
        put("shippingFee", f.shippingFee().toPlainString());
        put("allowedStates", String.join(",", f.allowedStates().stream().map(String::trim).toList()));
        put("codEnabled", String.valueOf(f.codEnabled()));
        put("codMinPrepaidPercent", String.valueOf(f.codMinPrepaidPercent()));
        put("codMaxOrder", f.codMaxOrder().toPlainString());
        put("pickupAddress", f.pickupAddress().trim());
        settings.refresh();
        var after = current();
        audit.record("SETTINGS_CHANGED", "settings", null, java.util.Map.of("before", before.toString(), "after", after.toString()));
        return after;
    }

    private void put(String key, String value) {
        jdbc.sql("insert into shop_setting (key, value) values (:k, :v) on conflict (key) do update set value = excluded.value, updated_at = now()")
                .param("k", key).param("v", value).update();
    }
}

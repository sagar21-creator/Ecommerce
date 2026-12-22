package com.example.shop;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Business settings, from the "shop" section of application.yml. */
@ConfigurationProperties(prefix = "shop")
public record ShopProperties(BigDecimal freeShippingAbove, BigDecimal shippingFee, List<String> allowedStates,
                             Cod cod, Pickup pickup) {
    public record Cod(boolean enabled, int minPrepaidPercent, BigDecimal maxOrder) {}
    public record Pickup(String address) {}

    public ShopProperties {
        allowedStates = allowedStates == null ? List.of() : List.copyOf(allowedStates);
    }
}

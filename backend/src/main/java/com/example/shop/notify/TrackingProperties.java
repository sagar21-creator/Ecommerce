package com.example.shop.notify;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Courier tracking page templates from application.yml (shop.tracking.urls). */
@ConfigurationProperties(prefix = "shop.tracking")
public record TrackingProperties(Map<String, String> urls) {
    public TrackingProperties {
        urls = urls == null ? Map.of() : Map.copyOf(urls);
    }
}

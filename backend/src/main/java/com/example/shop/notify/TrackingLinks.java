package com.example.shop.notify;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/** Builds a "track your parcel" link when the courier is one we have a page for. Otherwise returns null. */
public final class TrackingLinks {
    private TrackingLinks() {}

    public static String url(Map<String, String> templates, String courier, String trackingNo) {
        if (courier == null || trackingNo == null) return null;
        var name = courier.toLowerCase(Locale.ROOT);
        for (var e : templates.entrySet()) {
            if (name.contains(e.getKey().toLowerCase(Locale.ROOT))) {
                return e.getValue().replace("{id}", URLEncoder.encode(trackingNo.strip(), StandardCharsets.UTF_8));
            }
        }
        return null;
    }
}

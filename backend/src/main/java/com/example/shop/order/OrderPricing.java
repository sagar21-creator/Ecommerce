package com.example.shop.order;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Delivery charge and COD split. Plain arithmetic so it can be tested without Spring. */
public final class OrderPricing {
    private OrderPricing() {}

    public record Totals(BigDecimal subtotal, BigDecimal discount, BigDecimal shipping, BigDecimal total) {}

    public record CodOffer(boolean available, BigDecimal payNow, BigDecimal payOnDelivery) {}

    public static Totals totals(BigDecimal subtotal, BigDecimal discount, DeliveryType delivery,
                                BigDecimal freeShippingAbove, BigDecimal shippingFee) {
        var net = subtotal.subtract(discount);
        var shipping = delivery == DeliveryType.PICKUP || net.compareTo(freeShippingAbove) >= 0
                ? BigDecimal.ZERO : shippingFee;
        return new Totals(subtotal, discount, shipping, net.add(shipping));
    }

    /** The customer pays at least minPrepaidPercent now, rounded up to a whole rupee. */
    public static CodOffer codOffer(BigDecimal total, DeliveryType delivery, boolean enabled,
                                    int minPrepaidPercent, BigDecimal maxOrder) {
        var payNow = total.multiply(BigDecimal.valueOf(minPrepaidPercent))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.CEILING);
        var onDelivery = total.subtract(payNow);
        boolean ok = enabled && delivery == DeliveryType.COURIER
                && total.compareTo(maxOrder) <= 0 && onDelivery.compareTo(BigDecimal.ONE) >= 0;
        return ok ? new CodOffer(true, payNow, onDelivery)
                  : new CodOffer(false, total, BigDecimal.ZERO);
    }
}

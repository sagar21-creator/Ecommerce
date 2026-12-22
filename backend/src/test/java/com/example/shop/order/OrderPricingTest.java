package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class OrderPricingTest {
    private static BigDecimal n(String v) { return new BigDecimal(v); }

    @Test void deliveryChargeBelowThreshold() {
        var t = OrderPricing.totals(n("1000"), n("100"), DeliveryType.COURIER, n("1499"), n("79"));
        assertEquals(0, n("979").compareTo(t.total()));
    }
    @Test void freeDeliveryAtThreshold() {
        var t = OrderPricing.totals(n("1599"), n("100"), DeliveryType.COURIER, n("1499"), n("79"));
        assertEquals(0, t.shipping().signum());
    }
    @Test void pickupIsFree() {
        var t = OrderPricing.totals(n("500"), n("0"), DeliveryType.PICKUP, n("1499"), n("79"));
        assertEquals(0, n("500").compareTo(t.total()));
    }
    @Test void codSplitRoundsPrepaymentUp() {
        var o = OrderPricing.codOffer(n("933.30"), DeliveryType.COURIER, true, 30, n("5000"));
        assertTrue(o.available());
        assertEquals(0, n("280").compareTo(o.payNow()));
        assertEquals(0, n("653.30").compareTo(o.payOnDelivery()));
    }
    @Test void codNotForPickupOrLargeOrders() {
        assertFalse(OrderPricing.codOffer(n("500"), DeliveryType.PICKUP, true, 30, n("5000")).available());
        assertFalse(OrderPricing.codOffer(n("6000"), DeliveryType.COURIER, true, 30, n("5000")).available());
        assertFalse(OrderPricing.codOffer(n("500"), DeliveryType.COURIER, false, 30, n("5000")).available());
    }
}

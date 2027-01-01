package com.example.shop.returns;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** What a customer actually paid for returned items: the price minus their share of the coupon discount. */
public final class RefundMath {
    private RefundMath() {}

    /** unit price x quantity, reduced by the same percentage as the whole order was discounted. Shipping is not included. */
    public static BigDecimal maxRefund(BigDecimal unitPrice, int quantity, BigDecimal orderSubtotal, BigDecimal orderDiscount) {
        var gross = unitPrice.multiply(BigDecimal.valueOf(quantity));
        if (orderSubtotal.signum() <= 0 || orderDiscount.signum() <= 0) return gross.setScale(2, RoundingMode.HALF_UP);
        var net = gross.multiply(orderSubtotal.subtract(orderDiscount)).divide(orderSubtotal, 2, RoundingMode.HALF_UP);
        return net.max(BigDecimal.ZERO);
    }
}

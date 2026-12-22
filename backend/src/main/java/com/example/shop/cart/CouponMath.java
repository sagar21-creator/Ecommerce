package com.example.shop.cart;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Discount arithmetic only, so it can be tested without a database. */
public final class CouponMath {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private CouponMath() {}

    public static BigDecimal discount(String type, BigDecimal value, BigDecimal maxDiscount, BigDecimal subtotal) {
        var d = "PERCENT".equals(type)
                ? subtotal.multiply(value).divide(HUNDRED, 2, RoundingMode.HALF_UP)
                : value;
        if (maxDiscount != null && d.compareTo(maxDiscount) > 0) d = maxDiscount;
        if (d.compareTo(subtotal) > 0) d = subtotal;   // never more than the goods cost
        return d.setScale(2, RoundingMode.HALF_UP);
    }
}

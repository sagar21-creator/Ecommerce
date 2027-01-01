package com.example.shop.order;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The cancellation charge, kept separate so it can be tested on its own. */
public final class CancelMath {
    private CancelMath() {}

    /** Larger of percent-of-paid and the minimum, never more than what was paid, in whole paise. */
    public static BigDecimal fee(BigDecimal paid, BigDecimal percent, BigDecimal min) {
        var byPercent = paid.multiply(percent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        var fee = byPercent.max(min).min(paid);
        return fee.setScale(2, RoundingMode.HALF_UP);
    }
}

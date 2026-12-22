package com.example.shop.cart;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CouponMathTest {
    private static BigDecimal n(String v) { return new BigDecimal(v); }

    @Test void percentIsCapped() {
        assertEquals(n("150.00"), CouponMath.discount("PERCENT", n("10"), n("150"), n("2000")));
    }
    @Test void percentBelowCap() {
        assertEquals(n("59.90"), CouponMath.discount("PERCENT", n("10"), n("150"), n("599")));
    }
    @Test void percentWithoutCap() {
        assertEquals(n("33.33"), CouponMath.discount("PERCENT", n("10"), null, n("333.33")));
    }
    @Test void flatAmount() {
        assertEquals(n("100.00"), CouponMath.discount("FLAT", n("100"), null, n("999")));
    }
    @Test void discountNeverExceedsSubtotal() {
        assertEquals(n("50.00"), CouponMath.discount("FLAT", n("100"), null, n("50")));
    }
}

package com.example.shop.returns;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RefundMathTest {
    private static BigDecimal d(String s) { return new BigDecimal(s); }

    /** R-07 */
    @Test
    void couponShareIsTakenOff() {
        // two items of 500 each, order subtotal 1000, coupon 200: each item was really paid at 400
        assertEquals(d("400.00"), RefundMath.maxRefund(d("500"), 1, d("1000"), d("200")));
        assertEquals(d("800.00"), RefundMath.maxRefund(d("500"), 2, d("1000"), d("200")));
    }

    @Test
    void noDiscountMeansFullPrice() {
        assertEquals(d("1500.00"), RefundMath.maxRefund(d("500"), 3, d("1500"), d("0")));
    }

    @Test
    void roundsToPaise() {
        // 333 x 1 of a subtotal of 999 with a discount of 100: 333 x 899 / 999 = 299.67
        assertEquals(d("299.67"), RefundMath.maxRefund(d("333"), 1, d("999"), d("100")));
    }
}

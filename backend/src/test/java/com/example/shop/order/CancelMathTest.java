package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CancelMathTest {
    private static BigDecimal d(String s) { return new BigDecimal(s); }

    @Test
    void noChargeByDefault() {
        assertEquals(d("0.00"), CancelMath.fee(d("500.00"), d("0"), d("0")));
    }

    @Test
    void percentOfPaid() {
        assertEquals(d("15.00"), CancelMath.fee(d("500.00"), d("3"), d("0")));
    }

    @Test
    void minimumWinsWhenPercentIsSmaller() {
        assertEquals(d("20.00"), CancelMath.fee(d("300.00"), d("3"), d("20")));
    }

    @Test
    void neverMoreThanPaid() {
        assertEquals(d("50.00"), CancelMath.fee(d("50.00"), d("100"), d("80")));
    }

    @Test
    void roundsToPaise() {
        assertEquals(d("10.17"), CancelMath.fee(d("339.00"), d("3"), d("0")));
    }
}

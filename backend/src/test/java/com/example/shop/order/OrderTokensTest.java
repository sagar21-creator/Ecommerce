package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class OrderTokensTest {
    @Test void validTokenMatches() {
        var t = OrderTokens.sign("secret", "SH-AAAA1111");
        assertTrue(OrderTokens.matches("secret", "SH-AAAA1111", t));
    }
    @Test void tokenIsTiedToOrderAndSecret() {
        var t = OrderTokens.sign("secret", "SH-AAAA1111");
        assertFalse(OrderTokens.matches("secret", "SH-BBBB2222", t));
        assertFalse(OrderTokens.matches("other", "SH-AAAA1111", t));
        assertFalse(OrderTokens.matches("secret", "SH-AAAA1111", null));
        assertFalse(OrderTokens.matches("secret", "SH-AAAA1111", "guess"));
    }
}

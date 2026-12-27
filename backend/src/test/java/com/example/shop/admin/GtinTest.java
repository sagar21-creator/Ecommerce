package com.example.shop.admin;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GtinTest {
    @Test
    void acceptsRealCheckDigits() {
        assertTrue(Gtin.valid("4006381333931"));   // EAN-13
        assertTrue(Gtin.valid("036000291452"));    // UPC-A
        assertTrue(Gtin.valid("96385074"));        // EAN-8
    }

    @Test
    void rejectsWrongOrMalformedNumbers() {
        assertFalse(Gtin.valid("4006381333932"));
        assertFalse(Gtin.valid("12345"));
        assertFalse(Gtin.valid("40063813339ab"));
        assertFalse(Gtin.valid(null));
    }
}

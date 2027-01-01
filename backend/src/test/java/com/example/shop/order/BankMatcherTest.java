package com.example.shop.order;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class BankMatcherTest {
    private static UpiService.Open open(String no, String amt, String utr) {
        return new UpiService.Open(no, new BigDecimal(amt), utr, utr == null ? "CREATED" : "SUBMITTED");
    }

    @Test
    void exactMatchNeedsReferenceAndAmount() {
        var m = BankMatcher.match(List.of("12/01/2027,UPI/CR/412345678901/RAHUL,499.37,,10,499.37"), List.of(open("SH-A", "499.37", "412345678901")));
        assertEquals(1, m.size());
        assertEquals("EXACT", m.get(0).kind());
    }

    @Test
    void wrongReferenceIsNotMatched() {
        var m = BankMatcher.match(List.of("UPI/CR/999999999999/X,499.37"), List.of(open("SH-A", "499.37", "412345678901")));
        assertTrue(m.isEmpty());
    }

    @Test
    void amountOnlyWhenCustomerGaveNoReference() {
        var m = BankMatcher.match(List.of("UPI/CR/412345678901/X,1,499.37"), List.of(open("SH-A", "2000.00", null), open("SH-B", "499.37", null)));
        assertEquals(1, m.size());
        assertEquals("SH-B", m.get(0).orderNo());
        assertEquals("AMOUNT_ONLY", m.get(0).kind());
    }

    @Test
    void thousandsSeparatorsAreRead() {
        var m = BankMatcher.match(List.of("CR 1,499.37 UPI 412345678901"), List.of(open("SH-A", "1499.37", null)));
        assertEquals(1, m.size());
    }

    @Test
    void alertParsing() {
        var t = "Rs.499.37 credited to A/c XX1234 on 01-01-27 by UPI Ref No 412345678901. Avl Bal Rs 12,345.00";
        assertTrue(BankMatcher.isCredit(t));
        assertEquals(new BigDecimal("499.37"), BankMatcher.alertAmount(t));
        assertEquals("412345678901", BankMatcher.alertUtr(t));
        assertFalse(BankMatcher.isCredit("Rs.499.37 debited from A/c XX1234 UPI Ref 412345678901"));
    }

    /** R-01 */
    @Test
    void debitLinesNeverMatch() {
        var waiting = List.of(open("SH-A", "499.37", "412345678901"), open("SH-B", "250.10", null));
        assertTrue(BankMatcher.match(List.of("UPI/DR/412345678901/SHOP/OKBANK,499.37,,12000.00"), waiting).isEmpty());
        assertTrue(BankMatcher.match(List.of("01/01/27 Debit UPI 250.10 to RAHUL"), waiting).isEmpty());
        assertTrue(BankMatcher.match(List.of("WITHDRAWAL 250.10"), waiting).isEmpty());
        // the same amounts on credit lines still match
        assertEquals(1, BankMatcher.match(List.of("UPI/CR/412345678901/RAHUL,499.37,,12000.00"), waiting).size());
    }

    /** R-02 */
    @Test
    void oneLineMatchesAtMostOneOrder() {
        // credit 499.37 for SH-A, running balance 620.10 happens to be SH-B's amount
        var waiting = List.of(open("SH-A", "499.37", null), open("SH-B", "620.10", null));
        assertTrue(BankMatcher.match(List.of("UPI/CR/4123/RAHUL,499.37,,620.10"), waiting).isEmpty());
    }

    /** R-02: with the reference on the line the right order is still found */
    @Test
    void referenceBreaksTheTie() {
        var waiting = List.of(open("SH-A", "499.37", "412345678901"), open("SH-B", "620.10", null));
        var m = BankMatcher.match(List.of("UPI/CR/412345678901/RAHUL,499.37,,620.10"), waiting);
        assertEquals(1, m.size());
        assertEquals("SH-A", m.get(0).orderNo());
    }

    /** R-02: an order is matched once even if the amount repeats on two lines */
    @Test
    void anOrderIsMatchedOnce() {
        var waiting = List.of(open("SH-A", "499.37", null));
        assertEquals(1, BankMatcher.match(List.of("CR 499.37", "CR 499.37"), waiting).size());
    }

    /** R-04 */
    @Test
    void aPhoneNumberIsNotAReference() {
        var text = "Rs.499.37 credited to A/c XX1234 by RAHUL 919876543210 on 01-01-27";
        assertNull(BankMatcher.alertUtr(text));
        assertEquals("412345678901", BankMatcher.alertUtr(text + " UPI Ref No 412345678901"));
        assertEquals("412345678901", BankMatcher.alertUtr("credited. UTR: 412345678901"));
        assertEquals("412345678901", BankMatcher.alertUtr("RRN 412345678901 credited"));
        assertNull(BankMatcher.alertUtr("Call 912345678901"));   // unlabelled: ignored
    }

    /** R-04: in a statement a phone-like number is not saved as the customer's reference */
    @Test
    void statementDoesNotSavePhoneAsReference() {
        var m = BankMatcher.match(List.of("UPI/CR/919876543210/RAHUL,499.37"), List.of(open("SH-A", "499.37", null)));
        assertEquals(1, m.size());
        assertNull(m.get(0).utr());
    }
}

package com.example.shop.admin;

/** Checks barcode numbers (GTIN-8, 12, 13 and 14). Never makes one up. */
public final class Gtin {
    private Gtin() {}

    public static boolean valid(String code) {
        if (code == null || !code.matches("\\d{8}|\\d{12}|\\d{13}|\\d{14}")) return false;
        int sum = 0;
        for (int i = code.length() - 2, weight = 3; i >= 0; i--, weight = 4 - weight) {
            sum += (code.charAt(i) - '0') * weight;
        }
        return (10 - sum % 10) % 10 == code.charAt(code.length() - 1) - '0';
    }
}

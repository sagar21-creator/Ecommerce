package com.example.shop.returns;

/** Published after a return is filed or decided, so the customer gets an email. */
public final class ReturnEvents {
    private ReturnEvents() {}

    public record Requested(String orderNo) {}

    public record Decided(String orderNo, String itemTitle, String decision, String adminNote) {}
}

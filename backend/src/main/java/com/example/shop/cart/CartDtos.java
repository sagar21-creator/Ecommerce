package com.example.shop.cart;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class CartDtos {
    private CartDtos() {}

    public record Line(long variantId, String handle, String title, Map<String, String> options, String image,
                       BigDecimal price, BigDecimal mrp, int quantity, int stock, BigDecimal lineTotal, String issue) {}

    /** total is the amount before delivery. Delivery is added at checkout. */
    public record CartView(List<Line> lines, int itemCount, BigDecimal subtotal, BigDecimal discount, BigDecimal total,
                           String couponCode, String couponMessage,
                           BigDecimal freeShippingAbove, BigDecimal amountToFreeShipping) {}
}

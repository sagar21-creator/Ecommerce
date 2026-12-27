package com.example.shop.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

public final class OrderDtos {
    private OrderDtos() {}

    public record Contact(@NotBlank @Size(max = 100) String name,
                          @NotBlank @Email @Size(max = 254) String email,
                          @NotNull @Pattern(regexp = "[6-9][0-9]{9}") String phone) {}

    public record Address(@NotBlank @Size(max = 200) String line1, @Size(max = 200) String line2,
                          @NotBlank @Size(max = 80) String city, @NotBlank @Size(max = 80) String state,
                          @NotNull @Pattern(regexp = "[1-9][0-9]{5}") String pinCode) {}

    public record PlaceRequest(@NotNull @Valid Contact contact, @NotNull DeliveryType delivery, @Valid Address address,
                               @NotNull PaymentMode payment, @NotNull BigDecimal expectedTotal,
                               @AssertTrue boolean acceptTerms) {}

    public record Options(OrderPricing.Totals totals, OrderPricing.CodOffer cod,
                          List<String> allowedStates, String pickupAddress) {}

    public record Item(long id, String title, String sku, BigDecimal unitPrice, BigDecimal mrp, int quantity, int returnable) {}

    public record ReturnInfo(String title, int quantity, String reason, String status, String adminNote, OffsetDateTime createdAt) {}

    public record OrderView(String orderNo, String status, DeliveryType delivery, String contactName,
                            Map<String, Object> address, List<Item> items, BigDecimal subtotal, BigDecimal discount,
                            BigDecimal shippingFee, BigDecimal total, BigDecimal payNow, BigDecimal payOnDelivery,
                            String pickupCode, String pickupAddress, OffsetDateTime createdAt,
                            String courier, String trackingNo, String trackingUrl,
                            boolean canReturn, OffsetDateTime returnDeadline, List<ReturnInfo> returns,
                            String accessToken) {
        /** The access token is sent only once, when the order is placed. */
        public OrderView withToken(String token) {
            return new OrderView(orderNo, status, delivery, contactName, address, items, subtotal, discount,
                    shippingFee, total, payNow, payOnDelivery, pickupCode, pickupAddress, createdAt,
                    courier, trackingNo, trackingUrl, canReturn, returnDeadline, returns, token);
        }
    }
}

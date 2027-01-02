package com.example.shop.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

public final class AdminDtos {
    private AdminDtos() {}

    public record Page<T>(List<T> items, int page, boolean hasNext) {}

    // ----- orders -----
    public record OrderRow(String orderNo, String status, String contactName, String deliveryType,
                           BigDecimal total, BigDecimal codAmount, int items, OffsetDateTime createdAt) {}
    public record OrderLine(String title, String sku, BigDecimal unitPrice, int quantity) {}
    public record OrderDetail(OrderRow row, String email, String phone, Map<String, Object> address, String pickupCode,
                              String couponCode, BigDecimal subtotal, BigDecimal discount, BigDecimal shippingFee,
                              String courier, String trackingNo, List<OrderLine> lines, List<String> next) {}
    public record StatusChange(@NotBlank String status, @Size(max = 60) String courier, @Size(max = 60) String trackingNo) {}

    public record LowStock(String title, String sku, int stock) {}
    public record Dashboard(long ordersToday, long toShip, long pendingPayment, BigDecimal revenue30d,
                            List<LowStock> lowStock, List<OrderRow> recent) {}

    // ----- catalog -----
    public record ProductSummary(long id, String title, String handle, String brand, String category, String status,
                                 String image, int variants, int stock, BigDecimal priceFrom) {}
    public record ImageForm(@NotBlank @Size(max = 500) String url, @Size(max = 200) String alt) {}
    public record VariantForm(Long id, @NotBlank @Size(max = 40) String sku, @Size(max = 14) String gtin, Map<String, String> options,
                              @NotNull @DecimalMin("0.01") BigDecimal mrp, @NotNull @DecimalMin("0.01") BigDecimal price,
                              @DecimalMin("0.00") BigDecimal costPrice, @Min(0) int stock, @Min(1) int weightGrams,
                              @Size(max = 8) String hsnCode, Boolean active,
                              /** stock shown when the form was opened; the save applies only the change from this */ Integer stockBefore) {}
    public record ProductForm(Long id, @NotBlank @Size(max = 150) String title, @Size(max = 180) String handle,
                              @NotBlank @Size(max = 5000) String description, @Size(max = 80) String brand,
                              @NotNull Long categoryId, @Size(max = 60) String countryOfOrigin,
                              List<String> features, Map<String, String> specifications, @NotBlank String status,
                              @Size(max = 150) String metaTitle, @Size(max = 300) String metaDescription,
                              @Valid List<ImageForm> images, @NotEmpty @Valid List<VariantForm> variants) {}
    public record CategoryRow(long id, String name, String handle) {}
    public record NameOnly(@NotBlank @Size(max = 80) String name) {}
    public record StockChange(@Min(0) int stock) {}

    // ----- offers -----
    public record CouponRow(long id, String code, String type, BigDecimal value, BigDecimal minOrder, BigDecimal maxDiscount,
                            OffsetDateTime startsAt, OffsetDateTime endsAt, Integer totalLimit, int perCustomerLimit, int used) {}
    public record CouponForm(@NotBlank @Pattern(regexp = "[A-Za-z0-9]{3,30}") String code, @NotBlank String type,
                             @NotNull @DecimalMin("0.01") BigDecimal value, @DecimalMin("0") BigDecimal minOrder,
                             @DecimalMin("0.01") BigDecimal maxDiscount, @NotNull OffsetDateTime startsAt,
                             @NotNull OffsetDateTime endsAt, @Min(1) Integer totalLimit, @Min(1) int perCustomerLimit) {}
    public record CollectionRow(long id, String name, String handle, boolean active, int products) {}
    public record CollectionDetail(long id, String name, String handle, boolean active, List<ProductSummary> products) {}
    public record ProductIds(@NotNull List<Long> productIds) {}
    public record ActiveFlag(boolean active) {}
}

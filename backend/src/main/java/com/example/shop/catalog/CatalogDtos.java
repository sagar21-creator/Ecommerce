package com.example.shop.catalog;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** What the API returns. Entities never leave the service layer. */
public final class CatalogDtos {
    private CatalogDtos() {}

    public record CategoryDto(String name, String handle) implements Serializable {}

    public record CollectionDto(String name, String handle, String image) implements Serializable {}

    public record ProductCard(String handle, String title, String image,
                              BigDecimal price, BigDecimal mrp, int discountPercent, boolean inStock,
                              long variantId, int variantCount, String brand,
                              Double rating, int ratingCount) {}

    public record ProductPage(List<ProductCard> items, int page, int totalPages) {}

    public record VariantDto(Long id, String sku, Map<String, String> options,
                             BigDecimal price, BigDecimal mrp, int discountPercent, boolean inStock, String gtin) {}

    public record ProductDetail(String handle, String title, String description, String brand, CategoryDto category,
                                List<String> features, Map<String, String> specifications,
                                List<String> images, List<VariantDto> variants) {}
}

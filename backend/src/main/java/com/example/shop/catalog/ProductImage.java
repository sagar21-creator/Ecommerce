package com.example.shop.catalog;

import jakarta.persistence.*;

@Entity
public class ProductImage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long productId;
    private String url;
    private int position;

    protected ProductImage() {}

    public Long getProductId() { return productId; }
    public String getUrl() { return url; }
}

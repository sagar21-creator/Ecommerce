package com.example.shop.catalog;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.hibernate.annotations.Formula;

@Entity
public class Variant {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long productId;
    private String sku;
    private String gtin;
    private BigDecimal mrp;
    private BigDecimal price;
    private int stock;
    private boolean active;
    @Formula("jsonb_pretty(options)")
    private String optionsJson;

    protected Variant() {}

    public int discountPercent() {
        return mrp.subtract(price).multiply(BigDecimal.valueOf(100)).divide(mrp, 0, RoundingMode.DOWN).intValue();
    }
    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getSku() { return sku; }
    public String getGtin() { return gtin; }
    public BigDecimal getMrp() { return mrp; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    public String getOptionsJson() { return optionsJson; }
}

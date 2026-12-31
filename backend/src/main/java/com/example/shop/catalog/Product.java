package com.example.shop.catalog;

import jakarta.persistence.*;
import org.hibernate.annotations.Formula;

@Entity
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Category category;
    private String title;
    private String handle;
    private String description;
    private String brand;
    private String status;
    // jsonb columns, read as text
    @Formula("jsonb_pretty(features)")
    private String featuresJson;
    @Formula("jsonb_pretty(specifications)")
    private String specificationsJson;

    protected Product() {}

    public Long getId() { return id; }
    public Category getCategory() { return category; }
    public String getTitle() { return title; }
    public String getHandle() { return handle; }
    public String getStatus() { return status; }
    public String getDescription() { return description; }
    public String getBrand() { return brand; }
    public String getFeaturesJson() { return featuresJson; }
    public String getSpecificationsJson() { return specificationsJson; }
}

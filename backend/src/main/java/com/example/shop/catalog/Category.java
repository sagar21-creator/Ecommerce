package com.example.shop.catalog;

import jakarta.persistence.*;

@Entity
public class Category {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String handle;

    protected Category() {}

    public String getName() { return name; }
    public String getHandle() { return handle; }
}

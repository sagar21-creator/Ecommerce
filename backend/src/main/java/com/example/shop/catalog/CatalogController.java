package com.example.shop.catalog;

import com.example.shop.catalog.CatalogDtos.*;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService catalog;
    private final CollectionService collections;

    public CatalogController(CatalogService catalog, CollectionService collections) {
        this.catalog = catalog;
        this.collections = collections;
    }

    @GetMapping("/categories")
    List<CategoryDto> categories() {
        return catalog.categories();
    }

    @GetMapping("/products")
    ProductPage products(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "") String category,
                         @RequestParam(defaultValue = "") String brand,
                         @RequestParam(defaultValue = "") String collection,
                         @RequestParam(defaultValue = "0") int page) {
        return catalog.search(q, category, brand, collection, page);
    }

    @GetMapping("/brands")
    List<String> brands() {
        return catalog.brands();
    }

    @GetMapping("/collections")
    List<CollectionDto> collections() {
        return collections.list();
    }

    @GetMapping("/products/{handle}")
    ProductDetail product(@PathVariable String handle) {
        return catalog.get(handle);
    }
}

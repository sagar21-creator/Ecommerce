package com.example.shop.catalog;

import com.example.shop.catalog.CatalogDtos.*;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/categories")
    List<CategoryDto> categories() {
        return catalog.categories();
    }

    @GetMapping("/products")
    ProductPage products(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "") String category,
                         @RequestParam(defaultValue = "0") int page) {
        return catalog.search(q, category, page);
    }

    @GetMapping("/products/{handle}")
    ProductDetail product(@PathVariable String handle) {
        return catalog.get(handle);
    }
}

package com.example.shop.catalog;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ShelfController {
    private final ShelfService shelves;

    public ShelfController(ShelfService shelves) {
        this.shelves = shelves;
    }

    @GetMapping("/api/shelves")
    public ShelfService.Shelves get() {
        return shelves.get();
    }
}

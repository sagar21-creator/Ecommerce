package com.example.shop.catalog;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Old product links keep working after a product's handle changes (the admin panel records them). */
@RestController
public class RedirectController {
    private final JdbcClient jdbc;

    public RedirectController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/redirect")
    Map<String, String> redirect(@RequestParam String path) {
        if (path.length() > 200 || !path.startsWith("/products/")) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return jdbc.sql("select new_path from handle_redirect where old_path = :p").param("p", path).query(String.class).optional()
                .map(to -> Map.of("to", to)).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}

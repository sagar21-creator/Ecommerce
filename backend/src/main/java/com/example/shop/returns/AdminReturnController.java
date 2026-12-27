package com.example.shop.returns;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Staff only (the /api/admin/** rule in SecurityConfig). */
@RestController
@RequestMapping("/api/admin/returns")
public class AdminReturnController {
    private final AdminReturnService service;
    private final EvidenceStore store;

    public AdminReturnController(AdminReturnService service, EvidenceStore store) {
        this.service = service;
        this.store = store;
    }

    @GetMapping
    List<AdminReturnService.Row> list(@RequestParam(defaultValue = "") String status) {
        return service.list(status);
    }

    @PostMapping("/{id}/decide")
    AdminReturnService.Row decide(@PathVariable long id, @RequestBody AdminReturnService.Decision d) {
        return service.decide(id, d);
    }

    /** Streams a customer's photo or video. Spring's resource handling supports Range requests, so videos can seek. */
    @GetMapping("/file/{name}")
    ResponseEntity<FileSystemResource> file(@PathVariable String name) throws IOException {
        var path = store.path(name);
        if (!Files.isRegularFile(path)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var type = switch (name.substring(name.lastIndexOf('.') + 1)) {
            case "jpg" -> MediaType.IMAGE_JPEG;
            case "png" -> MediaType.IMAGE_PNG;
            case "webp" -> MediaType.parseMediaType("image/webp");
            case "webm" -> MediaType.parseMediaType("video/webm");
            case "mov" -> MediaType.parseMediaType("video/quicktime");
            default -> MediaType.parseMediaType("video/mp4");
        };
        return ResponseEntity.ok().contentType(type).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff").body(new FileSystemResource(path));
    }
}

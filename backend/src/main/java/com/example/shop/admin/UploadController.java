package com.example.shop.admin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Product picture upload. Files go to a local folder here; before going live this should move to object storage
 * (for example Cloudflare R2 or S3) so that pictures survive a redeploy.
 */
@RestController
@RequestMapping("/api/admin")
public class UploadController {
    private final Path dir;

    public UploadController(@Value("${app.upload-dir:uploads}") String dir) throws IOException {
        this.dir = Path.of(dir).toAbsolutePath();
        Files.createDirectories(this.dir);
    }

    @PostMapping("/uploads")
    Map<String, String> upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.getSize() > 3L * 1024 * 1024) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Picture is too large. Keep it under 3 MB");
        var bytes = file.getBytes();
        var ext = sniff(bytes);
        if (ext == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPG, PNG or WebP pictures are accepted");
        var name = UUID.randomUUID() + "." + ext;
        Files.write(dir.resolve(name), bytes);
        return Map.of("url", "/uploads/" + name);
    }

    /** Looks at the file's first bytes, not at its name or declared type. SVG is refused on purpose. */
    static String sniff(byte[] b) {
        if (b.length > 12 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "jpg";
        if (b.length > 12 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "png";
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";
        return null;
    }
}

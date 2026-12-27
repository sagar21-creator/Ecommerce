package com.example.shop.returns;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Photos and unboxing videos for return claims. Kept in a private folder, never under /uploads, so only the
 * customer (with their order link) and shop staff can see them. Move to private object storage before launch.
 */
@Component
public class EvidenceStore {
    public static final Pattern NAME = Pattern.compile("^[A-Z0-9]{4,20}-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp|mp4|webm|mov)$");
    static final long MAX_IMAGE = 5L * 1024 * 1024;
    static final long MAX_VIDEO = 40L * 1024 * 1024;
    static final int MAX_FILES = 6;
    private final Path dir;

    public EvidenceStore(@Value("${app.private-dir:private}") String dir) throws IOException {
        this.dir = Path.of(dir).toAbsolutePath().resolve("returns");
        Files.createDirectories(this.dir);
    }

    /** Looks at the first bytes of the file. Returns the extension, or null if it is not a picture or video we accept. */
    static String sniff(byte[] b) {
        if (b.length < 12) return null;
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "jpg";
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "png";
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";
        if ((b[0] & 0xFF) == 0x1A && (b[1] & 0xFF) == 0x45 && (b[2] & 0xFF) == 0xDF && (b[3] & 0xFF) == 0xA3) return "webm";
        if (b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') {
            return b[8] == 'q' && b[9] == 't' ? "mov" : "mp4";
        }
        return null;
    }

    static boolean video(String ext) { return ext.equals("mp4") || ext.equals("webm") || ext.equals("mov"); }

    public String save(String orderNo, MultipartFile file) throws IOException {
        byte[] head;
        try (InputStream in = file.getInputStream()) { head = in.readNBytes(16); }
        var ext = sniff(head);
        if (ext == null) throw bad("Send a JPG, PNG or WebP photo, or an MP4, WebM or MOV video");
        if (file.getSize() > (video(ext) ? MAX_VIDEO : MAX_IMAGE)) {
            throw bad(video(ext) ? "Video is too large. Keep it under 40 MB" : "Photo is too large. Keep it under 5 MB");
        }
        try (Stream<Path> s = Files.list(dir)) {
            if (s.filter(p -> p.getFileName().toString().startsWith(orderNo + "-")).count() >= MAX_FILES) {
                throw bad("You can add up to " + MAX_FILES + " files for one order");
            }
        }
        var name = orderNo + "-" + UUID.randomUUID() + "." + ext;
        file.transferTo(dir.resolve(name));
        return name;
    }

    public boolean exists(String name) {
        return NAME.matcher(name).matches() && Files.isRegularFile(dir.resolve(name));
    }

    /** Only call with a name that matched NAME. That pattern cannot contain a slash or dots, so it cannot leave the folder. */
    public Path path(String name) {
        if (!NAME.matcher(name).matches()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return dir.resolve(name);
    }

    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
}

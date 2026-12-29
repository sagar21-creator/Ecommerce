package com.example.shop.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Home page banners. GET /api/banners is public. /api/admin/banners is owner only (SecurityConfig). */
@RestController
public class BannerController {
    public record Banner(long id, String eyebrow, String title, String note, String cta, String href, String image, int sortOrder, boolean active) implements java.io.Serializable {}
    public record Form(@Size(max = 60) String eyebrow, @NotBlank @Size(max = 80) String title, @Size(max = 140) String note,
                       @NotBlank @Size(max = 30) String cta, @NotBlank @Size(max = 200) String href,
                       @Size(max = 300) String image, int sortOrder, boolean active) {}

    private final JdbcClient jdbc;

    public BannerController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private List<Banner> list(boolean onlyActive) {
        return jdbc.sql("select id, eyebrow, title, note, cta, href, image, sort_order, active from banner where (not :a or active) order by sort_order, id")
                .param("a", onlyActive).query((rs, i) -> new Banner(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getString(7), rs.getInt(8), rs.getBoolean(9))).list();
    }

    @GetMapping("/api/banners")
    @Cacheable("banners")
    public List<Banner> active() {
        return list(true);
    }

    @GetMapping("/api/admin/banners")
    public List<Banner> all() {
        return list(false);
    }

    /** Links must stay on this site or be https, and pictures must be ours or https. Nothing like javascript: gets in. */
    private static void check(Form f) {
        if (!(f.href().startsWith("/") && !f.href().startsWith("//")) && !f.href().startsWith("https://")) bad("The link must start with / or https://");
        if (f.image() != null && !f.image().isBlank() && !f.image().startsWith("/uploads/") && !f.image().startsWith("https://")) bad("Upload a picture or use an https:// address");
    }

    private static void bad(String m) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }

    @PostMapping("/api/admin/banners")
    @CacheEvict(value = "banners", allEntries = true)
    public List<Banner> add(@Valid @RequestBody Form f) {
        check(f);
        jdbc.sql("insert into banner(eyebrow, title, note, cta, href, image, sort_order, active) values (:e, :t, :n, :c, :h, :i, :s, :a)")
                .param("e", blank(f.eyebrow())).param("t", f.title().strip()).param("n", blank(f.note())).param("c", f.cta().strip())
                .param("h", f.href().strip()).param("i", blank(f.image())).param("s", f.sortOrder()).param("a", f.active()).update();
        return list(false);
    }

    @PutMapping("/api/admin/banners/{id}")
    @CacheEvict(value = "banners", allEntries = true)
    public List<Banner> update(@PathVariable long id, @Valid @RequestBody Form f) {
        check(f);
        int n = jdbc.sql("update banner set eyebrow=:e, title=:t, note=:n, cta=:c, href=:h, image=:i, sort_order=:s, active=:a where id=:id")
                .param("e", blank(f.eyebrow())).param("t", f.title().strip()).param("n", blank(f.note())).param("c", f.cta().strip())
                .param("h", f.href().strip()).param("i", blank(f.image())).param("s", f.sortOrder()).param("a", f.active()).param("id", id).update();
        if (n == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return list(false);
    }

    @DeleteMapping("/api/admin/banners/{id}")
    @CacheEvict(value = "banners", allEntries = true)
    public List<Banner> delete(@PathVariable long id) {
        jdbc.sql("delete from banner where id = :id").param("id", id).update();
        return list(false);
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.strip(); }
}

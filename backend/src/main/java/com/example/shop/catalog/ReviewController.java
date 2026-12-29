package com.example.shop.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Product reviews. Reading approved reviews is public. Writing needs a login and a delivered order of that product,
 * and the review stays hidden until the owner approves it (see AdminReviewController).
 */
@RestController
public class ReviewController {
    public record Item(long id, String author, int rating, String title, String body, OffsetDateTime createdAt) {}
    public record Summary(double average, int count, int[] stars, List<Item> items, boolean canReview, boolean reviewed) {}
    public record Form(@Min(1) @Max(5) int rating, @Size(max = 100) String title, @NotBlank @Size(min = 5, max = 1500) String body) {}

    private final JdbcClient jdbc;

    public ReviewController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private long productId(String handle) {
        return jdbc.sql("select id from product where handle = :h and status = 'ACTIVE'").param("h", handle).query(Long.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Long userId(Principal p) {
        if (p == null) return null;
        return jdbc.sql("select id from app_user where lower(email) = lower(:e)").param("e", p.getName()).query(Long.class).optional().orElse(null);
    }

    private boolean bought(long user, long product) {
        return jdbc.sql("""
                select exists (select 1 from orders o join order_item i on i.order_id = o.id join variant v on v.id = i.variant_id
                                where o.user_id = :u and o.status = 'DELIVERED' and v.product_id = :p)
                """).param("u", user).param("p", product).query(Boolean.class).single();
    }

    @GetMapping("/api/products/{handle}/reviews")
    public Summary list(@PathVariable String handle, Principal principal) {
        long pid = productId(handle);
        int[] stars = new int[5];
        jdbc.sql("select rating, count(*) from review where product_id = :p and status = 'APPROVED' group by rating").param("p", pid)
                .query((rs, i) -> { stars[rs.getInt(1) - 1] = rs.getInt(2); return 0; }).list();
        int count = 0, sum = 0;
        for (int i = 0; i < 5; i++) { count += stars[i]; sum += stars[i] * (i + 1); }
        List<Item> items = jdbc.sql("""
                select id, author_name, rating, title, body, created_at from review
                 where product_id = :p and status = 'APPROVED' order by created_at desc limit 30
                """).param("p", pid).query((rs, i) -> new Item(rs.getLong(1), rs.getString(2), rs.getInt(3), rs.getString(4), rs.getString(5),
                rs.getObject(6, OffsetDateTime.class))).list();
        Long uid = userId(principal);
        boolean reviewed = uid != null && jdbc.sql("select exists (select 1 from review where product_id = :p and user_id = :u)")
                .param("p", pid).param("u", uid).query(Boolean.class).single();
        boolean can = uid != null && !reviewed && bought(uid, pid);
        double avg = count == 0 ? 0 : Math.round(sum * 10.0 / count) / 10.0;
        return new Summary(avg, count, stars, items, can, reviewed);
    }

    @PostMapping("/api/products/{handle}/reviews")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void write(@PathVariable String handle, @Valid @RequestBody Form f, Principal principal) {
        long pid = productId(handle);
        Long uid = userId(principal);
        if (uid == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (!bought(uid, pid)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only customers who received this product can review it");
        String name = jdbc.sql("select name from app_user where id = :u").param("u", uid).query(String.class).single().trim();
        // show first name and last initial only
        String[] parts = name.split("\\s+");
        String shown = parts.length > 1 ? parts[0] + " " + parts[parts.length - 1].charAt(0) + "." : parts[0];
        try {
            jdbc.sql("insert into review (product_id, user_id, author_name, rating, title, body) values (:p, :u, :n, :r, :t, :b)")
                    .param("p", pid).param("u", uid).param("n", shown.length() > 60 ? shown.substring(0, 60) : shown).param("r", f.rating())
                    .param("t", f.title() == null || f.title().isBlank() ? null : f.title().trim()).param("b", f.body().trim()).update();
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this product");
        }
    }
}

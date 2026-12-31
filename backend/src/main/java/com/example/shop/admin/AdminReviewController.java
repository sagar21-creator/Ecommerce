package com.example.shop.admin;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Owner approves or rejects reviews. Owner only (SecurityConfig: /api/admin/** needs OWNER). */
@RestController
@RequestMapping("/api/admin/reviews")
public class AdminReviewController {
    public record Row(long id, String product, String handle, String author, int rating, String title, String body, String status, OffsetDateTime createdAt) {}

    private final JdbcClient jdbc;
    private final AuditLog audit;

    public AdminReviewController(JdbcClient jdbc, AuditLog audit) {
        this.audit = audit;
        this.jdbc = jdbc;
    }

    @GetMapping
    public List<Row> list(@RequestParam(defaultValue = "PENDING") String status) {
        if (!List.of("PENDING", "APPROVED", "REJECTED").contains(status)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return jdbc.sql("""
                select r.id, p.title, p.handle, r.author_name, r.rating, r.title, r.body, r.status, r.created_at
                  from review r join product p on p.id = r.product_id where r.status = :s order by r.created_at desc limit 200
                """).param("s", status).query((rs, i) -> new Row(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5),
                rs.getString(6), rs.getString(7), rs.getString(8), rs.getObject(9, OffsetDateTime.class))).list();
    }

    @PostMapping("/{id}/decide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decide(@PathVariable long id, @RequestBody Map<String, String> body) {
        String s = body.get("status");
        if (!"APPROVED".equals(s) && !"REJECTED".equals(s) && !"PENDING".equals(s)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        int n = jdbc.sql("update review set status = :s, decided_at = now() where id = :id").param("s", s).param("id", id).update();
        if (n == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        audit.record("REVIEW_" + s, "review", id, Map.of());
    }
}

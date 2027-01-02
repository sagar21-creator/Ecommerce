package com.example.shop.admin;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/** Owner can see what staff and owner changed, newest first. */
@RestController
@RequestMapping("/api/admin/activity")
public class ActivityController {
    public record Row(long id, String who, String action, String entity, Long entityId, String details, OffsetDateTime at) {}

    private final JdbcClient jdbc;

    public ActivityController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public List<Row> list(@RequestParam(defaultValue = "100") int limit) {
        return jdbc.sql("""
                select a.id, coalesce(u.name, u.email, a.actor, 'system'), a.action, a.entity, a.entity_id, a.details::text, a.created_at
                  from audit_log a left join app_user u on u.id = a.user_id order by a.id desc limit :n
                """).param("n", Math.max(1, Math.min(limit, 500)))
                .query((rs, i) -> new Row(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), (Long) rs.getObject(5), rs.getString(6),
                        rs.getObject(7, OffsetDateTime.class))).list();
    }
}

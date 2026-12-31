package com.example.shop.admin;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes "who did what" for changes made in the admin panel. The person is whoever is signed in when it is called.
 * A failure here is logged and never stops the change itself.
 */
@Component
public class AuditLog {
    private static final Logger log = LoggerFactory.getLogger(AuditLog.class);
    private final JdbcClient jdbc;
    private final JsonMapper json;

    public AuditLog(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String action, String entity, Long entityId, Map<String, Object> details) {
        try {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            if (a == null || !a.isAuthenticated()) return;
            var uid = jdbc.sql("select id from app_user where lower(email) = lower(:e)").param("e", a.getName()).query(Long.class).optional().orElse(null);
            if (uid == null) return;
            jdbc.sql("insert into audit_log (user_id, action, entity, entity_id, details) values (:u, :a, :e, :i, cast(:d as jsonb))")
                    .param("u", uid).param("a", action).param("e", entity).param("i", entityId)
                    .param("d", json.writeValueAsString(details == null ? Map.of() : details)).update();
        } catch (Exception e) {
            log.warn("Could not write audit entry {} {}: {}", action, entity, e.toString());
        }
    }
}

package com.example.shop.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Owner only (see SecurityConfig). Staff are normal customer accounts that the owner promotes.
 * The OWNER role itself can never be given or taken here. It is set by hand in the database.
 */
@RestController
@RequestMapping("/api/admin/staff")
public class StaffController {
    public record Person(long id, String name, String email, String role) {}
    public record Add(@NotBlank @Email String email) {}

    private final JdbcClient jdbc;
    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    private final AuditLog audit;

    public StaffController(JdbcClient jdbc, FindByIndexNameSessionRepository<? extends Session> sessions, AuditLog audit) {
        this.audit = audit;
        this.jdbc = jdbc;
        this.sessions = sessions;
    }

    @GetMapping
    List<Person> list() {
        return jdbc.sql("select id, name, email, role from app_user where role in ('OWNER','STAFF') order by role desc, name")
                .query((rs, i) -> new Person(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4))).list();
    }

    @PostMapping
    @Transactional
    List<Person> add(@Valid @RequestBody Add a) {
        var email = a.email().strip().toLowerCase(Locale.ROOT);
        var u = jdbc.sql("select id, role, email_verified from app_user where lower(email) = :e").param("e", email)
                .query((rs, i) -> new Object[] {rs.getLong(1), rs.getString(2), rs.getBoolean(3)}).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No account with this email. Ask them to create an account on the shop first."));
        if (!(Boolean) u[2]) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This person has not confirmed their email yet. Ask them to open the confirmation email, or sign in with Google.");
        if ("OWNER".equals(u[1])) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This account is already the owner.");
        jdbc.sql("update app_user set role = 'STAFF' where id = :id").param("id", u[0]).update();
        audit.record("STAFF_ADDED", "user", (Long) u[0], java.util.Map.of("email", email));
        endSessions(email);
        return list();
    }

    @DeleteMapping("/{id}")
    @Transactional
    List<Person> remove(@PathVariable long id, Principal me) {
        var email = jdbc.sql("select email from app_user where id = :id and role = 'STAFF'").param("id", id).query(String.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Staff member not found"));
        jdbc.sql("update app_user set role = 'CUSTOMER' where id = :id").param("id", id).update();
        audit.record("STAFF_REMOVED", "user", id, java.util.Map.of("email", email));
        endSessions(email);
        return list();
    }

    /** Roles are read at sign-in, so end the person's sessions. They sign in again and get the new role. */
    private void endSessions(String email) {
        sessions.findByPrincipalName(email).keySet().forEach(sessions::deleteById);
    }
}

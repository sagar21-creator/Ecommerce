package com.example.shop.auth;

import com.example.shop.notify.EmailTemplates;
import com.example.shop.notify.Mailer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Email links to verify an address or reset a password. Only a hash of each link is stored, links work once. */
@Service
public class EmailTokenService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcClient jdbc;
    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final Mailer mailer;
    private final StringRedisTemplate redis;
    private final FindByIndexNameSessionRepository<? extends Session> sessions;
    private final String appUrl, support;

    public EmailTokenService(JdbcClient jdbc, AppUserRepository users, PasswordEncoder encoder, Mailer mailer, StringRedisTemplate redis,
                             FindByIndexNameSessionRepository<? extends Session> sessions,
                             @Value("${app.url}") String appUrl, @Value("${app.support-email:}") String support) {
        this.jdbc = jdbc;
        this.users = users;
        this.encoder = encoder;
        this.mailer = mailer;
        this.redis = redis;
        this.sessions = sessions;
        this.appUrl = appUrl;
        this.support = support;
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String issue(long userId, String purpose, Duration life) {
        var bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        var token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.sql("delete from email_token where user_id = :u and purpose = :p and used_at is null").param("u", userId).param("p", purpose).update();
        jdbc.sql("insert into email_token(user_id, purpose, token_hash, expires_at) values (:u, :p, :h, now() + make_interval(secs => :s))")
                .param("u", userId).param("p", purpose).param("h", hash(token)).param("s", (double) life.toSeconds()).update();
        return token;
    }

    public void sendVerification(String email) {
        users.findByEmailIgnoreCase(email).filter(u -> !u.isEmailVerified()).ifPresent(u -> {
            var t = issue(u.getId(), "VERIFY", Duration.ofDays(2));
            mailer.send(u.getEmail(), EmailTemplates.verifyEmail(u.getName(), appUrl + "/account/verify?token=" + t, support));
        });
    }

    /** Always looks the same from outside, so nobody can use it to find out who has an account. Max 3 per hour per address. */
    public void sendReset(String email) {
        var clean = email.strip().toLowerCase(Locale.ROOT);
        var key = "reset-mail:" + clean;
        var n = redis.opsForValue().increment(key);
        if (n != null && n == 1) redis.expire(key, Duration.ofHours(1));
        if (n != null && n > 3) return;
        users.findByEmailIgnoreCase(clean).filter(u -> u.getPasswordHash() != null).ifPresent(u -> {
            var t = issue(u.getId(), "RESET", Duration.ofHours(1));
            mailer.send(u.getEmail(), EmailTemplates.passwordReset(u.getName(), appUrl + "/account/reset?token=" + t, support));
        });
    }

    /** Marks the link used and returns the user id, or fails if it is unknown, used or expired. */
    private long consume(String token, String purpose) {
        return jdbc.sql("update email_token set used_at = now() where token_hash = :h and purpose = :p and used_at is null and expires_at > now() returning user_id")
                .param("h", hash(token)).param("p", purpose).query(Long.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "This link has expired or was already used"));
    }

    @Transactional
    public void verify(String token, String password) {
        var id = consume(token, "VERIFY");
        var u = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "This link has expired or was already used"));
        // R-09: the link alone is not enough, otherwise whoever typed someone else's email at sign-up could
        // have it verified by that person. A wrong password throws, which also keeps the link unused.
        if (u.getPasswordHash() == null || password == null || !encoder.matches(password, u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enter the password you chose when you signed up. If you did not sign up, ignore this email.");
        }
        u.markVerified();
    }

    @Transactional
    public void reset(String token, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        var id = consume(token, "RESET");
        var u = users.findById(id).orElseThrow();
        u.changePassword(encoder.encode(password));
        // log out everywhere, in case someone else had the old password
        sessions.findByPrincipalName(u.getEmail()).keySet().forEach(sessions::deleteById);
        redis.delete("login-fail:" + u.getEmail());
    }
}

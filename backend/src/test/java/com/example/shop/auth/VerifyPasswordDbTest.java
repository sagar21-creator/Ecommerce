package com.example.shop.auth;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

/** R-09: the email link alone must not verify an account. Runs in CI against PostgreSQL. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class VerifyPasswordDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired AccountService accounts;
    @Autowired EmailTokenService tokens;

    private String linkFor(String email) {
        long uid = jdbc.sql("select id from app_user where email = :e").param("e", email).query(Long.class).single();
        var t = "tok-" + email;
        jdbc.sql("insert into email_token(user_id, purpose, token_hash, expires_at) values (:u,'VERIFY',:h, now() + interval '1 day')")
                .param("u", uid).param("h", EmailTokenService.hash(t)).update();
        return t;
    }

    private boolean verified(String email) {
        return jdbc.sql("select email_verified from app_user where email = :e").param("e", email).query(Boolean.class).single();
    }

    @Test
    void verifyNeedsTheSignupPassword() {
        var email = "victim-r09@example.com";
        accounts.register("Attacker", email, "attacker-pass-1");
        var t = linkFor(email);

        assertThrows(ResponseStatusException.class, () -> tokens.verify(t, "some-other-pass"));
        assertFalse(verified(email));
        // the wrong attempt did not burn the link
        tokens.verify(t, "attacker-pass-1");
        assertTrue(verified(email));
    }
}

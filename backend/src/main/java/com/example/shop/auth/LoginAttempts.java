package com.example.shop.auth;

import java.time.Duration;
import java.util.Locale;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Blocks password guessing: 10 wrong tries per email, then a 15 minute wait. */
@Component
public class LoginAttempts {
    private static final int LIMIT = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private final StringRedisTemplate redis;

    public LoginAttempts(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean blocked(String email) {
        var count = redis.opsForValue().get(key(email));
        return count != null && Integer.parseInt(count) >= LIMIT;
    }

    public void failed(String email) {
        var count = redis.opsForValue().increment(key(email));
        if (count != null && count == 1) redis.expire(key(email), WINDOW);
    }

    public void succeeded(String email) {
        redis.delete(key(email));
    }

    private String key(String email) {
        return "login-fail:" + email.strip().toLowerCase(Locale.ROOT);
    }
}

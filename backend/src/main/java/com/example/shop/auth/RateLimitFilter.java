package com.example.shop.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Slows down guessing and spam on the sensitive POST endpoints: a fixed number of calls per address and time window.
 * If Redis is down it lets requests through (the other protections still apply) and logs once per failure.
 */
public class RateLimitFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    record Rule(String name, String prefix, String suffix, int limit, Duration window) {
        boolean matches(String path) {
            return path.startsWith(prefix) && (suffix.isEmpty() || path.endsWith(suffix));
        }
    }

    static final List<Rule> RULES = List.of(
            new Rule("login", "/api/auth/login", "", 20, Duration.ofMinutes(15)),
            new Rule("register", "/api/auth/register", "", 10, Duration.ofHours(1)),
            new Rule("forgot", "/api/auth/forgot", "", 5, Duration.ofHours(1)),
            new Rule("token", "/api/auth/reset", "", 20, Duration.ofHours(1)),
            new Rule("token", "/api/auth/verify", "", 20, Duration.ofHours(1)),
            new Rule("utr", "/api/orders/", "/upi/reference", 20, Duration.ofMinutes(10)),
            new Rule("checkout", "/api/checkout", "", 30, Duration.ofMinutes(10)),
            new Rule("hook", "/api/hooks/", "", 120, Duration.ofMinutes(1)));

    private final StringRedisTemplate redis;

    public RateLimitFilter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
        if ("POST".equals(req.getMethod())) {
            var path = req.getRequestURI();
            for (var r : RULES) {
                if (!r.matches(path)) continue;
                if (over(r, req.getRemoteAddr())) {
                    res.setStatus(429);
                    res.setHeader("Retry-After", String.valueOf(r.window().toSeconds()));
                    res.setContentType("application/problem+json");
                    res.getWriter().write("{\"status\":429,\"detail\":\"Too many attempts. Please wait a few minutes and try again.\"}");
                    return;
                }
                break;
            }
        }
        chain.doFilter(req, res);
    }

    private boolean over(Rule r, String ip) {
        try {
            var key = "rl:" + r.name() + ":" + ip;
            var n = redis.opsForValue().increment(key);
            if (n != null && n == 1) redis.expire(key, r.window());
            return n != null && n > r.limit();
        } catch (Exception e) {
            log.warn("Rate limit check skipped, Redis problem: {}", e.toString());
            return false;
        }
    }
}

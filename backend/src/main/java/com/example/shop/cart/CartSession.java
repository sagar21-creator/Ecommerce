package com.example.shop.cart;

import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Finds the current visitor's cart: the account cart if signed in, otherwise the cookie cart. */
@Component
public class CartSession {
    public static final String COOKIE = "cart_token";
    private final CartService carts;
    private final boolean secureCookie;

    public CartSession(CartService carts, @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookie) {
        this.carts = carts;
        this.secureCookie = secureCookie;
    }

    public Long cartId(Principal p, String cookie, HttpServletResponse res, boolean create) {
        UUID token = parse(cookie);
        if (p != null) {
            Long id = carts.cartFor(p.getName(), token, true);
            if (token != null) write(res, token, Duration.ZERO);   // guest cart is now merged into the account
            return id;
        }
        if (token == null && create) {
            token = UUID.randomUUID();
            write(res, token, Duration.ofDays(30));
        }
        return carts.cartFor(null, token, create);
    }

    private static UUID parse(String value) {
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void write(HttpServletResponse res, UUID token, Duration age) {
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, token.toString())
                .httpOnly(true).secure(secureCookie).sameSite("Lax").path("/").maxAge(age).build().toString());
    }
}

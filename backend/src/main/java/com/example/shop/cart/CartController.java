package com.example.shop.cart;

import com.example.shop.cart.CartDtos.CartView;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

/** Works for guests (cookie) and signed-in customers (account). */
@RestController
@RequestMapping("/api/cart")
public class CartController {
    public record AddRequest(@NotNull Long variantId, @Min(1) @Max(10) int quantity) {}
    public record QuantityRequest(@Min(0) @Max(10) int quantity) {}
    public record CouponRequest(@NotBlank @Size(max = 30) String code) {}

    private static final String COOKIE = "cart_token";
    private final CartService carts;
    private final boolean secureCookie;

    public CartController(CartService carts, @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookie) {
        this.carts = carts;
        this.secureCookie = secureCookie;
    }

    @GetMapping
    CartView get(Principal p, @CookieValue(name = COOKIE, required = false) String cookie, HttpServletResponse res) {
        Long id = cartId(p, cookie, res, false);
        return id == null ? carts.emptyView() : carts.view(id);
    }

    @PostMapping("/items")
    CartView add(@Valid @RequestBody AddRequest r, Principal p,
                 @CookieValue(name = COOKIE, required = false) String cookie, HttpServletResponse res) {
        long id = cartId(p, cookie, res, true);
        carts.add(id, r.variantId(), r.quantity());
        return carts.view(id);
    }

    @PutMapping("/items/{variantId}")
    CartView set(@PathVariable long variantId, @Valid @RequestBody QuantityRequest r, Principal p,
                 @CookieValue(name = COOKIE, required = false) String cookie, HttpServletResponse res) {
        long id = cartId(p, cookie, res, true);
        carts.setQuantity(id, variantId, r.quantity());
        return carts.view(id);
    }

    @DeleteMapping("/items/{variantId}")
    CartView remove(@PathVariable long variantId, Principal p,
                    @CookieValue(name = COOKIE, required = false) String cookie, HttpServletResponse res) {
        long id = cartId(p, cookie, res, true);
        carts.setQuantity(id, variantId, 0);
        return carts.view(id);
    }

    @PostMapping("/coupon")
    CartView applyCoupon(@Valid @RequestBody CouponRequest r, Principal p,
                         @CookieValue(name = COOKIE, required = false) String cookie, HttpServletResponse res) {
        long id = cartId(p, cookie, res, true);
        carts.applyCoupon(id, r.code());
        return carts.view(id);
    }

    @DeleteMapping("/coupon")
    CartView removeCoupon(Principal p, @CookieValue(name = COOKIE, required = false) String cookie,
                          HttpServletResponse res) {
        long id = cartId(p, cookie, res, true);
        carts.removeCoupon(id);
        return carts.view(id);
    }

    private Long cartId(Principal p, String cookie, HttpServletResponse res, boolean create) {
        UUID token = parse(cookie);
        if (p != null) {
            Long id = carts.cartFor(p.getName(), token, true);
            if (token != null) writeCookie(res, token, Duration.ZERO);   // guest cart is now merged into the account
            return id;
        }
        if (token == null && create) {
            token = UUID.randomUUID();
            writeCookie(res, token, Duration.ofDays(30));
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

    private void writeCookie(HttpServletResponse res, UUID token, Duration age) {
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, token.toString())
                .httpOnly(true).secure(secureCookie).sameSite("Lax").path("/").maxAge(age).build().toString());
    }
}

package com.example.shop.order;

import com.example.shop.cart.CartSession;
import com.example.shop.order.OrderDtos.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class CheckoutController {
    private final OrderService orders;
    private final CartSession session;

    public CheckoutController(OrderService orders, CartSession session) {
        this.orders = orders;
        this.session = session;
    }

    @GetMapping("/checkout/options")
    Options options(@RequestParam DeliveryType delivery, Principal p,
                    @CookieValue(name = CartSession.COOKIE, required = false) String cookie, HttpServletResponse res) {
        return orders.options(cartId(p, cookie, res), delivery);
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    OrderView place(@Valid @RequestBody PlaceRequest r, Principal p,
                    @CookieValue(name = CartSession.COOKIE, required = false) String cookie, HttpServletResponse res) {
        long cartId = cartId(p, cookie, res);
        return orders.place(cartId, p == null ? null : orders.userId(p.getName()), r);
    }

    @GetMapping("/orders/{orderNo}")
    OrderView order(@PathVariable String orderNo, Principal p,
                    @RequestHeader(name = "X-Order-Email", required = false) String email) {
        return orders.require(orderNo, p == null ? null : orders.userId(p.getName()), email);
    }

    private long cartId(Principal p, String cookie, HttpServletResponse res) {
        Long id = session.cartId(p, cookie, res, false);
        if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty");
        return id;
    }
}

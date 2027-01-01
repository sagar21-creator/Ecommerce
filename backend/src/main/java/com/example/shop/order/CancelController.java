package com.example.shop.order;

import java.security.Principal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders/{orderNo}/cancel")
public class CancelController {
    private final CancelService cancel;
    private final OrderService orders;

    public CancelController(CancelService cancel, OrderService orders) {
        this.cancel = cancel;
        this.orders = orders;
    }

    @GetMapping
    CancelService.Info info(@PathVariable String orderNo, Principal p, @RequestHeader(name = "X-Order-Token", required = false) String token) {
        return cancel.info(orderNo, p == null ? null : orders.userId(p.getName()), token);
    }

    @PostMapping
    CancelService.Info cancel(@PathVariable String orderNo, Principal p, @RequestHeader(name = "X-Order-Token", required = false) String token) {
        return cancel.cancel(orderNo, p == null ? null : orders.userId(p.getName()), token);
    }
}

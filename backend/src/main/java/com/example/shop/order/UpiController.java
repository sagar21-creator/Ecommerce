package com.example.shop.order;

import java.security.Principal;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/** The customer's side of UPI payment: show the QR details, then send the bank reference. */
@RestController
@RequestMapping("/api/orders/{orderNo}/upi")
public class UpiController {
    private final UpiService upi;
    private final OrderService orders;

    public UpiController(UpiService upi, OrderService orders) {
        this.upi = upi;
        this.orders = orders;
    }

    @GetMapping
    UpiService.Info info(@PathVariable String orderNo, Principal p, @RequestHeader(name = "X-Order-Token", required = false) String token) {
        return upi.info(orderNo, p == null ? null : orders.userId(p.getName()), token);
    }

    @PostMapping("/reference")
    Map<String, String> reference(@PathVariable String orderNo, @RequestBody Map<String, String> body, Principal p,
                                  @RequestHeader(name = "X-Order-Token", required = false) String token) {
        upi.submitUtr(orderNo, p == null ? null : orders.userId(p.getName()), token, body.get("utr"));
        return Map.of("status", "SUBMITTED");
    }
}

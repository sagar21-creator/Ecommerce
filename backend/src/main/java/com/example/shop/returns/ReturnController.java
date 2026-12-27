package com.example.shop.returns;

import com.example.shop.order.OrderService;
import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/orders/{orderNo}/returns")
public class ReturnController {
    private final ReturnService returns;
    private final OrderService orders;
    private final EvidenceStore store;

    public ReturnController(ReturnService returns, OrderService orders, EvidenceStore store) {
        this.returns = returns;
        this.orders = orders;
        this.store = store;
    }

    @PostMapping("/evidence")
    Map<String, String> evidence(@PathVariable String orderNo, Principal p, @RequestParam("file") MultipartFile file,
                                 @RequestHeader(name = "X-Order-Token", required = false) String token) throws IOException {
        orders.require(orderNo, p == null ? null : orders.userId(p.getName()), token);
        return Map.of("name", store.save(orderNo, file));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    void file(@PathVariable String orderNo, Principal p, @RequestBody ReturnService.Claim claim,
              @RequestHeader(name = "X-Order-Token", required = false) String token) {
        returns.file(orderNo, p == null ? null : orders.userId(p.getName()), token, claim);
    }
}

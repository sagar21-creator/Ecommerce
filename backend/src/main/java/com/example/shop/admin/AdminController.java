package com.example.shop.admin;

import com.example.shop.admin.AdminDtos.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/** Everything under /api/admin needs an OWNER or STAFF login (see SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminOrderService orders;
    private final AdminCatalogService catalog;
    private final AdminMarketingService marketing;

    public AdminController(AdminOrderService orders, AdminCatalogService catalog, AdminMarketingService marketing) {
        this.orders = orders;
        this.catalog = catalog;
        this.marketing = marketing;
    }

    @GetMapping("/dashboard")
    Dashboard dashboard() {
        return orders.dashboard();
    }

    @GetMapping("/orders")
    AdminDtos.Page<OrderRow> orders(@RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String q,
                                    @RequestParam(defaultValue = "0") int page) {
        return orders.list(status, q, page);
    }

    @GetMapping("/orders/{orderNo}")
    OrderDetail order(@PathVariable String orderNo) {
        return orders.detail(orderNo);
    }

    @PostMapping("/orders/{orderNo}/status")
    OrderDetail changeStatus(@PathVariable String orderNo, @Valid @RequestBody StatusChange change) {
        return orders.change(orderNo, change);
    }

    @GetMapping("/products")
    AdminDtos.Page<ProductSummary> products(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String status,
                                            @RequestParam(defaultValue = "0") int page) {
        return catalog.list(q, status, page);
    }

    @GetMapping("/products/{id}")
    ProductForm product(@PathVariable long id) {
        return catalog.get(id);
    }

    @PostMapping("/products")
    Map<String, Long> createProduct(@Valid @RequestBody ProductForm form) {
        return Map.of("id", catalog.save(null, form));
    }

    @PutMapping("/products/{id}")
    Map<String, Long> updateProduct(@PathVariable long id, @Valid @RequestBody ProductForm form) {
        return Map.of("id", catalog.save(id, form));
    }

    @PutMapping("/variants/{id}/stock")
    void stock(@PathVariable long id, @Valid @RequestBody StockChange change) {
        catalog.setStock(id, change.stock());
    }

    @GetMapping("/categories")
    List<CategoryRow> categories() {
        return catalog.categories();
    }

    @PostMapping("/categories")
    CategoryRow addCategory(@Valid @RequestBody NameOnly body) {
        return catalog.addCategory(body.name());
    }

    @GetMapping("/coupons")
    List<CouponRow> coupons() {
        return marketing.coupons();
    }

    @PostMapping("/coupons")
    void addCoupon(@Valid @RequestBody CouponForm form) {
        marketing.addCoupon(form);
    }

    @PostMapping("/coupons/{id}/end")
    void endCoupon(@PathVariable long id) {
        marketing.endCoupon(id);
    }

    @GetMapping("/collections")
    List<CollectionRow> collections() {
        return marketing.collections();
    }

    @PostMapping("/collections")
    Map<String, Long> addCollection(@Valid @RequestBody NameOnly body) {
        return Map.of("id", marketing.addCollection(body.name()));
    }

    @GetMapping("/collections/{id}")
    CollectionDetail collection(@PathVariable long id) {
        return marketing.collection(id);
    }

    @PutMapping("/collections/{id}/products")
    void collectionProducts(@PathVariable long id, @Valid @RequestBody ProductIds body) {
        marketing.setProducts(id, body.productIds());
    }

    @PutMapping("/collections/{id}/active")
    void collectionActive(@PathVariable long id, @RequestBody ActiveFlag body) {
        marketing.setActive(id, body.active());
    }
}

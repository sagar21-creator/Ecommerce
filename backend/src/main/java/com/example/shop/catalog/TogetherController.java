package com.example.shop.catalog;

import com.example.shop.catalog.CatalogDtos.ProductCard;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/**
 * "Bought together". Products that real customers put in the same order as this one, most often first. While the shop has
 * too few orders for that, it falls back to in-stock products from other categories and says so (basis = "suggested").
 */
@RestController
public class TogetherController {
    public record Together(String basis, List<ProductCard> items) {}

    private final JdbcClient jdbc;
    private final CatalogService catalog;

    public TogetherController(JdbcClient jdbc, CatalogService catalog) {
        this.jdbc = jdbc;
        this.catalog = catalog;
    }

    @GetMapping("/api/products/{handle}/together")
    public Together together(@PathVariable String handle) {
        var pid = jdbc.sql("select id from product where handle = :h and status = 'ACTIVE'").param("h", handle).query(Long.class).optional().orElse(null);
        if (pid == null) return new Together("none", List.of());
        var ids = jdbc.sql("""
                select v2.product_id from order_item i1
                  join variant v1 on v1.id = i1.variant_id
                  join orders o on o.id = i1.order_id and o.status <> 'CANCELLED'
                  join order_item i2 on i2.order_id = i1.order_id and i2.id <> i1.id
                  join variant v2 on v2.id = i2.variant_id
                 where v1.product_id = :p and v2.product_id <> :p
                 group by v2.product_id order by count(distinct o.id) desc, v2.product_id limit 8
                """).param("p", pid).query(Long.class).list();
        var items = pick(catalog.cardsByIds(ids));
        if (items.size() >= 2) return new Together("orders", items);
        var more = jdbc.sql("""
                select p.id from product p
                 where p.status = 'ACTIVE' and p.id <> :p and p.category_id <> (select category_id from product where id = :p)
                   and exists (select 1 from variant v where v.product_id = p.id and v.active and v.stock > 0)
                 order by (select count(*) from order_item i join variant v on v.id = i.variant_id where v.product_id = p.id) desc, p.id desc limit 8
                """).param("p", pid).query(Long.class).list();
        return new Together("suggested", pick(catalog.cardsByIds(more)));
    }

    /** Two products a customer can add in one tap: in stock, one variant. */
    private static List<ProductCard> pick(List<ProductCard> cards) {
        return cards.stream().filter(c -> c.inStock() && c.variantCount() == 1).limit(2).toList();
    }
}

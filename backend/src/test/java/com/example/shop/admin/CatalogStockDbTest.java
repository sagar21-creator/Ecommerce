package com.example.shop.admin;

import static org.junit.jupiter.api.Assertions.*;

import com.example.shop.admin.AdminDtos.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** R-08: a stale product form must not undo sales. Runs in CI against PostgreSQL. */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest
class CatalogStockDbTest {
    @Autowired JdbcClient jdbc;
    @Autowired AdminCatalogService catalog;

    private ProductForm formWith(long productId, VariantForm v) {
        var p = catalog.get(productId);
        return new ProductForm(p.id(), p.title(), p.handle(), p.description(), p.brand(), p.categoryId(), p.countryOfOrigin(),
                p.features(), p.specifications(), p.status(), p.metaTitle(), p.metaDescription(), p.images(), List.of(v));
    }

    private int stock(long id) {
        return jdbc.sql("select stock from variant where id = :i").param("i", id).query(Integer.class).single();
    }

    @Test
    void saveKeepsSalesMadeWhileFormWasOpen() {
        long vid = jdbc.sql("select id from variant where active order by id limit 1").query(Long.class).single();
        long pid = jdbc.sql("select product_id from variant where id = :i").param("i", vid).query(Long.class).single();
        jdbc.sql("update variant set stock = 10 where id = :i").param("i", vid).update();
        var v = catalog.get(pid).variants().stream().filter(x -> x.id() == vid).findFirst().orElseThrow();
        assertEquals(10, v.stockBefore());

        jdbc.sql("update variant set stock = 8 where id = :i").param("i", vid).update(); // two sold meanwhile
        var edited = new VariantForm(v.id(), v.sku(), v.gtin(), v.options(), v.mrp(), v.price(), v.costPrice(), 12,
                v.weightGrams(), v.hsnCode(), true, v.stockBefore()); // admin adds 2
        catalog.save(pid, formWith(pid, edited));
        assertEquals(10, stock(vid)); // 8 + 2, not 12

        var noBefore = new VariantForm(v.id(), v.sku(), v.gtin(), v.options(), v.mrp(), v.price(), v.costPrice(), 99,
                v.weightGrams(), v.hsnCode(), true, null);
        catalog.save(pid, formWith(pid, noBefore));
        assertEquals(10, stock(vid)); // no baseline: stock is left alone
    }
}

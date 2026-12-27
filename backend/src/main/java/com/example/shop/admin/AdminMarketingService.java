package com.example.shop.admin;

import com.example.shop.admin.AdminDtos.*;
import com.example.shop.common.ResourceNotFoundException;
import java.util.List;
import java.util.Set;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Coupons and collections. */
@Service
public class AdminMarketingService {
    private final JdbcClient jdbc;
    private final AdminCatalogService catalog;

    public AdminMarketingService(JdbcClient jdbc, AdminCatalogService catalog) {
        this.jdbc = jdbc;
        this.catalog = catalog;
    }

    // ----- coupons -----
    @Transactional(readOnly = true)
    public List<CouponRow> coupons() {
        return jdbc.sql("""
                select c.id, c.code, c.type, c.value, c.min_order, c.max_discount, c.starts_at, c.ends_at, c.total_limit,
                       c.per_customer_limit,
                       (select count(*) from orders o where o.coupon_id = c.id and o.status <> 'CANCELLED') as used
                  from coupon c order by c.id desc
                """).query((rs, n) -> new CouponRow(rs.getLong("id"), rs.getString("code"), rs.getString("type"),
                rs.getBigDecimal("value"), rs.getBigDecimal("min_order"), rs.getBigDecimal("max_discount"),
                rs.getObject("starts_at", java.time.OffsetDateTime.class), rs.getObject("ends_at", java.time.OffsetDateTime.class),
                (Integer) rs.getObject("total_limit"), rs.getInt("per_customer_limit"), rs.getInt("used"))).list();
    }

    @Transactional
    public void addCoupon(CouponForm f) {
        if (!Set.of("PERCENT", "FLAT").contains(f.type())) throw bad("Choose percent or flat");
        if ("PERCENT".equals(f.type()) && f.value().compareTo(java.math.BigDecimal.valueOf(100)) > 0) {
            throw bad("A percent discount cannot be more than 100");
        }
        if (!f.endsAt().isAfter(f.startsAt())) throw bad("The end date must be after the start date");
        try {
            jdbc.sql("""
                    insert into coupon(code, type, value, min_order, max_discount, starts_at, ends_at, total_limit, per_customer_limit)
                    values (:code, :type, :value, :min, :max, :s, :e, :tl, :pl)
                    """).param("code", f.code().toUpperCase()).param("type", f.type()).param("value", f.value())
                    .param("min", f.minOrder() == null ? java.math.BigDecimal.ZERO : f.minOrder()).param("max", f.maxDiscount())
                    .param("s", f.startsAt()).param("e", f.endsAt()).param("tl", f.totalLimit()).param("pl", f.perCustomerLimit()).update();
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A coupon with this code already exists");
        } catch (DataIntegrityViolationException e) {
            throw bad("Please check the coupon values");
        }
    }

    @Transactional
    public void endCoupon(long id) {
        jdbc.sql("update coupon set ends_at = greatest(now(), starts_at + interval '1 second') where id = :id and ends_at > now()")
                .param("id", id).update();
    }

    // ----- collections -----
    @Transactional(readOnly = true)
    public List<CollectionRow> collections() {
        return jdbc.sql("""
                select c.id, c.name, c.handle, c.active, (select count(*) from collection_product cp where cp.collection_id = c.id) as n
                  from collection c order by c.id
                """).query((rs, n) -> new CollectionRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getInt(5))).list();
    }

    @Transactional
    @CacheEvict(value = "collections", allEntries = true)
    public long addCollection(String name) {
        return jdbc.sql("insert into collection(name, handle) values (:n, :h) returning id")
                .param("n", name.strip()).param("h", catalog.uniqueCollectionHandle(name)).query(Long.class).single();
    }

    @Transactional(readOnly = true)
    public CollectionDetail collection(long id) {
        var head = jdbc.sql("select name, handle, active from collection where id = :id").param("id", id)
                .query((rs, n) -> new Object[]{rs.getString(1), rs.getString(2), rs.getBoolean(3)}).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Collection not found"));
        var products = jdbc.sql("""
                select p.id, p.title, p.handle, p.brand, c.name as cat, p.status,
                       (select url from product_image i where i.product_id = p.id order by position, id limit 1) as img
                  from collection_product cp join product p on p.id = cp.product_id join category c on c.id = p.category_id
                 where cp.collection_id = :id order by cp.position
                """).param("id", id).query((rs, n) -> new ProductSummary(rs.getLong("id"), rs.getString("title"), rs.getString("handle"),
                rs.getString("brand"), rs.getString("cat"), rs.getString("status"), rs.getString("img"), 0, 0, null)).list();
        return new CollectionDetail(id, (String) head[0], (String) head[1], (Boolean) head[2], products);
    }

    @Transactional
    @CacheEvict(value = "collections", allEntries = true)
    public void setProducts(long id, List<Long> productIds) {
        jdbc.sql("select id from collection where id = :id for update").param("id", id).query(Long.class).optional()
                .orElseThrow(() -> new ResourceNotFoundException("Collection not found"));
        jdbc.sql("delete from collection_product where collection_id = :id").param("id", id).update();
        int pos = 0;
        for (var pid : productIds.stream().distinct().toList()) {
            jdbc.sql("insert into collection_product(collection_id, product_id, position) values (:c, :p, :pos)")
                    .param("c", id).param("p", pid).param("pos", pos++).update();
        }
    }

    @Transactional
    @CacheEvict(value = "collections", allEntries = true)
    public void setActive(long id, boolean active) {
        jdbc.sql("update collection set active = :a where id = :id").param("a", active).param("id", id).update();
    }

    private static ResponseStatusException bad(String m) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, m);
    }
}

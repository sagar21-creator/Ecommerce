package com.example.shop.admin;

import com.example.shop.admin.AdminDtos.*;
import com.example.shop.common.ResourceNotFoundException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AdminCatalogService {
    private static final int PAGE = 20;
    private static final Set<String> STATUSES = Set.of("DRAFT", "ACTIVE", "ARCHIVED");

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public AdminCatalogService(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    static String slug(String s) {
        var n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        var out = n.replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return out.isEmpty() ? "item" : out;
    }

    private String uniqueSlug(String table, String wanted, Long ownId) {
        var base = slug(wanted);
        var candidate = base;
        for (int i = 2; ; i++) {
            long clash = jdbc.sql("select count(*) from " + table + " where handle = :h and id <> :id")
                    .param("h", candidate).param("id", ownId == null ? -1L : ownId).query(Long.class).single();
            if (clash == 0) return candidate;
            candidate = base + "-" + i;
        }
    }

    // ----- products -----
    @Transactional(readOnly = true)
    public AdminDtos.Page<ProductSummary> list(String q, String status, int page) {
        var rows = jdbc.sql("""
                select p.id, p.title, p.handle, p.brand, c.name as cat, p.status,
                       (select url from product_image i where i.product_id = p.id order by position, id limit 1) as img,
                       (select count(*) from variant v where v.product_id = p.id and v.active) as nv,
                       (select coalesce(sum(stock), 0) from variant v where v.product_id = p.id and v.active) as st,
                       (select min(price) from variant v where v.product_id = p.id and v.active) as pf
                  from product p join category c on c.id = p.category_id
                 where (:status = '' or p.status = :status)
                   and (:q = '' or p.title ilike '%' || :q || '%' or p.brand ilike '%' || :q || '%')
                 order by p.id desc limit :lim offset :off
                """).param("status", status).param("q", q.strip()).param("lim", PAGE + 1).param("off", Math.max(page, 0) * PAGE)
                .query((rs, n) -> new ProductSummary(rs.getLong("id"), rs.getString("title"), rs.getString("handle"),
                        rs.getString("brand"), rs.getString("cat"), rs.getString("status"), rs.getString("img"),
                        rs.getInt("nv"), rs.getInt("st"), rs.getBigDecimal("pf"))).list();
        boolean more = rows.size() > PAGE;
        return new AdminDtos.Page<>(more ? rows.subList(0, PAGE) : rows, Math.max(page, 0), more);
    }

    @Transactional(readOnly = true)
    public ProductForm get(long id) {
        return jdbc.sql("""
                select id, title, handle, description, brand, category_id, country_of_origin,
                       features::text as features, specifications::text as specs, status, meta_title, meta_description
                  from product where id = :id
                """).param("id", id).query((rs, n) -> {
            var images = jdbc.sql("select url, alt_text from product_image where product_id = :id order by position, id")
                    .param("id", id).query((r, i) -> new ImageForm(r.getString(1), r.getString(2))).list();
            var variants = jdbc.sql("""
                    select id, sku, gtin, options::text, mrp, price, cost_price, stock, weight_grams, hsn_code, active
                      from variant where product_id = :id and active order by id
                    """).param("id", id).query((r, i) -> new VariantForm(r.getLong(1), r.getString(2), r.getString(3),
                    map(r.getString(4)), r.getBigDecimal(5), r.getBigDecimal(6), r.getBigDecimal(7), r.getInt(8),
                    r.getInt(9), r.getString(10), r.getBoolean(11), r.getInt(8))).list();
            return new ProductForm(rs.getLong("id"), rs.getString("title"), rs.getString("handle"), rs.getString("description"),
                    rs.getString("brand"), rs.getLong("category_id"), rs.getString("country_of_origin"),
                    json.readValue(rs.getString("features"), new TypeReference<List<String>>() {}), map(rs.getString("specs")),
                    rs.getString("status"), rs.getString("meta_title"), rs.getString("meta_description"), images, variants);
        }).optional().orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private Map<String, String> map(String value) {
        return json.readValue(value, new TypeReference<Map<String, String>>() {});
    }

    @Transactional
    @CacheEvict(value = {"categories", "brands", "collections"}, allEntries = true)
    public long save(Long id, ProductForm f) {
        if (!STATUSES.contains(f.status())) throw bad("Choose Draft, Active or Archived");
        var skus = new LinkedHashSet<String>();
        for (var v : f.variants()) {
            if (v.price().compareTo(v.mrp()) > 0) throw bad("Selling price of " + v.sku() + " cannot be higher than the MRP");
            if (v.gtin() != null && !v.gtin().isBlank() && !Gtin.valid(v.gtin())) {
                throw bad("The barcode (GTIN) " + v.gtin() + " is not valid. Leave it empty if you do not have one");
            }
            if (!skus.add(v.sku().strip())) throw bad("SKU " + v.sku() + " is used twice");
        }
        var features = json.writeValueAsString(f.features() == null ? List.of() : f.features());
        var specs = json.writeValueAsString(f.specifications() == null ? Map.of() : f.specifications());
        var origin = f.countryOfOrigin() == null || f.countryOfOrigin().isBlank() ? "India" : f.countryOfOrigin().strip();
        var brand = f.brand() == null || f.brand().isBlank() ? null : f.brand().strip();

        long pid;
        if (id == null) {
            var handle = uniqueSlug("product", f.handle() == null || f.handle().isBlank() ? f.title() : f.handle(), null);
            pid = jdbc.sql("""
                    insert into product(category_id, title, handle, description, brand, country_of_origin, features, specifications,
                                        status, meta_title, meta_description)
                    values (:cat, :title, :handle, :descr, :brand, :origin, cast(:features as jsonb), cast(:specs as jsonb),
                            :status, :mt, :md) returning id
                    """).param("cat", f.categoryId()).param("title", f.title().strip()).param("handle", handle)
                    .param("descr", f.description().strip()).param("brand", brand).param("origin", origin)
                    .param("features", features).param("specs", specs).param("status", f.status())
                    .param("mt", blankToNull(f.metaTitle())).param("md", blankToNull(f.metaDescription()))
                    .query(Long.class).single();
        } else {
            pid = id;
            var old = jdbc.sql("select handle from product where id = :id").param("id", pid).query(String.class).optional()
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            var handle = f.handle() == null || f.handle().isBlank() ? old : uniqueSlug("product", f.handle(), pid);
            jdbc.sql("""
                    update product set category_id = :cat, title = :title, handle = :handle, description = :descr, brand = :brand,
                           country_of_origin = :origin, features = cast(:features as jsonb), specifications = cast(:specs as jsonb),
                           status = :status, meta_title = :mt, meta_description = :md, updated_at = now() where id = :id
                    """).param("cat", f.categoryId()).param("title", f.title().strip()).param("handle", handle)
                    .param("descr", f.description().strip()).param("brand", brand).param("origin", origin)
                    .param("features", features).param("specs", specs).param("status", f.status())
                    .param("mt", blankToNull(f.metaTitle())).param("md", blankToNull(f.metaDescription())).param("id", pid).update();
            if (!handle.equals(old)) {
                // Keep old links (and Google's index) working
                jdbc.sql("""
                        insert into handle_redirect(old_path, new_path) values (:o, :n)
                        on conflict (old_path) do update set new_path = excluded.new_path
                        """).param("o", "/products/" + old).param("n", "/products/" + handle).update();
            }
        }

        // pictures: replaced as a whole (nothing else points at these rows)
        jdbc.sql("delete from product_image where product_id = :id").param("id", pid).update();
        int pos = 0;
        for (var img : f.images() == null ? List.<ImageForm>of() : f.images()) {
            jdbc.sql("insert into product_image(product_id, url, alt_text, position) values (:p, :u, :a, :pos)")
                    .param("p", pid).param("u", img.url().strip())
                    .param("a", img.alt() == null || img.alt().isBlank() ? f.title() : img.alt().strip()).param("pos", pos++).update();
        }

        // variants: update or add, and switch off the ones that were removed (orders still point at them)
        var kept = new ArrayList<Long>();
        for (var v : f.variants()) {
            var options = json.writeValueAsString(v.options() == null ? Map.of() : v.options());
            var gtin = blankToNull(v.gtin());
            try {
                if (v.id() != null) {
                    jdbc.sql("select stock from variant where id = :id and product_id = :p for update")
                            .param("id", v.id()).param("p", pid).query(Integer.class).optional()
                            .orElseThrow(() -> bad("Variant " + v.sku() + " does not belong to this product"));
                    // the form carries the stock it was opened with; only the change made by the admin is applied,
                    // so sales made while the form was open are kept. Without it, stock is left as it is.
                    int delta = v.stockBefore() == null ? 0 : v.stock() - v.stockBefore();
                    jdbc.sql("""
                            update variant set sku = :sku, gtin = :gtin, options = cast(:opt as jsonb), mrp = :mrp, price = :price,
                                   cost_price = :cost, stock = stock + :delta, weight_grams = :w, hsn_code = :hsn, active = true where id = :id
                            """).param("sku", v.sku().strip()).param("gtin", gtin).param("opt", options).param("mrp", v.mrp())
                            .param("price", v.price()).param("cost", v.costPrice()).param("delta", delta)
                            .param("w", v.weightGrams()).param("hsn", blankToNull(v.hsnCode())).param("id", v.id()).update();
                    movement(v.id(), delta, "ADJUST");
                    kept.add(v.id());
                } else {
                    long vid = jdbc.sql("""
                            insert into variant(product_id, sku, gtin, options, mrp, price, cost_price, stock, weight_grams, hsn_code)
                            values (:p, :sku, :gtin, cast(:opt as jsonb), :mrp, :price, :cost, :stock, :w, :hsn) returning id
                            """).param("p", pid).param("sku", v.sku().strip()).param("gtin", gtin).param("opt", options)
                            .param("mrp", v.mrp()).param("price", v.price()).param("cost", v.costPrice()).param("stock", v.stock())
                            .param("w", v.weightGrams()).param("hsn", blankToNull(v.hsnCode())).query(Long.class).single();
                    movement(vid, v.stock(), "PURCHASE");
                    kept.add(vid);
                }
            } catch (DuplicateKeyException e) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The SKU " + v.sku() + " is already used by another variant");
            }
        }
        jdbc.sql("update variant set active = false where product_id = :p and id not in (:ids)")
                .param("p", pid).param("ids", kept).update();
        return pid;
    }

    private void movement(long variantId, int delta, String reason) {
        if (delta == 0) return;
        jdbc.sql("insert into stock_movement(variant_id, quantity, reason) values (:v, :q, :r)")
                .param("v", variantId).param("q", delta).param("r", reason).update();
    }

    /** Quick stock edit from the product list. */
    @Transactional
    public void setStock(long variantId, int stock) {
        int old = jdbc.sql("select stock from variant where id = :id for update").param("id", variantId)
                .query(Integer.class).optional().orElseThrow(() -> new ResourceNotFoundException("Variant not found"));
        jdbc.sql("update variant set stock = :s where id = :id").param("s", stock).param("id", variantId).update();
        movement(variantId, stock - old, "ADJUST");
    }

    // ----- categories -----
    @Transactional(readOnly = true)
    public List<CategoryRow> categories() {
        return jdbc.sql("select id, name, handle from category order by name")
                .query((rs, n) -> new CategoryRow(rs.getLong(1), rs.getString(2), rs.getString(3))).list();
    }

    @Transactional
    @CacheEvict(value = "categories", allEntries = true)
    public CategoryRow addCategory(String name) {
        var handle = uniqueSlug("category", name, null);
        long id = jdbc.sql("insert into category(name, handle) values (:n, :h) returning id")
                .param("n", name.strip()).param("h", handle).query(Long.class).single();
        return new CategoryRow(id, name.strip(), handle);
    }

    String uniqueCollectionHandle(String name) {
        return uniqueSlug("collection", name, null);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}

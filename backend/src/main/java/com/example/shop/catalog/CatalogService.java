package com.example.shop.catalog;

import com.example.shop.catalog.CatalogDtos.*;
import com.example.shop.common.ResourceNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional(readOnly = true)
public class CatalogService {
    private static final int PAGE_SIZE = 12;
    private final ProductRepository products;
    private final VariantRepository variants;
    private final ProductImageRepository images;
    private final CategoryRepository categories;
    private final JsonMapper json;
    private final CollectionService collections;
    private final SearchService searcher;
    private final org.springframework.jdbc.core.simple.JdbcClient jdbc;

    public CatalogService(ProductRepository products, VariantRepository variants,
                          ProductImageRepository images, CategoryRepository categories, JsonMapper json,
                          CollectionService collections, SearchService searcher,
                          org.springframework.jdbc.core.simple.JdbcClient jdbc) {
        this.products = products;
        this.variants = variants;
        this.images = images;
        this.categories = categories;
        this.json = json;
        this.collections = collections;
        this.searcher = searcher;
        this.jdbc = jdbc;
    }

    @Cacheable("categories")
    public List<CategoryDto> categories() {
        return categories.withActiveProducts().stream()
                .map(c -> new CategoryDto(c.getName(), c.getHandle()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    @Cacheable("brands")
    public List<String> brands() {
        return new ArrayList<>(products.brands());
    }

    public ProductPage search(String q, String category, String brand, String collection, int page) {
        var inCollection = !collection.isBlank();
        // Hibernate dislikes an empty IN list, so a collection with no products gets an id that cannot exist
        var memberIds = inCollection ? collections.productIds(collection) : List.<Long>of();
        if (!q.isBlank()) return smartSearch(q, category, brand, inCollection ? memberIds : null, page);
        var pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("id"));
        var found = products.search("", category, brand, inCollection,
                memberIds.isEmpty() ? List.of(-1L) : memberIds, pageable);
        // inside a collection the shop's own order wins (a routine is cleanse, treat, moisturise, protect)
        var ordered = inCollection
                ? found.getContent().stream().sorted(java.util.Comparator.comparingInt(p -> memberIds.indexOf(p.getId()))).toList()
                : found.getContent();
        return new ProductPage(cards(ordered), found.getNumber(), found.getTotalPages());
    }

    private ProductPage smartSearch(String q, String category, String brand, List<Long> only, int page) {
        var ids = searcher.find(q, category, brand).ids();
        if (only != null) ids = ids.stream().filter(only::contains).toList();
        int from = Math.max(page, 0) * PAGE_SIZE;
        var slice = from >= ids.size() ? List.<Long>of() : ids.subList(from, Math.min(ids.size(), from + PAGE_SIZE));
        var byId = products.findAllById(slice).stream().collect(Collectors.toMap(Product::getId, p -> p));
        var ordered = slice.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
        return new ProductPage(cards(ordered), Math.max(page, 0), (ids.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    /** Cards for these product ids, in this order (products that are not on sale are left out). */
    public List<ProductCard> cardsByIds(List<Long> ids) {
        var byId = products.findAllById(ids).stream().filter(p -> "ACTIVE".equals(p.getStatus())).collect(Collectors.toMap(Product::getId, p -> p));
        return cards(ids.stream().map(byId::get).filter(java.util.Objects::nonNull).toList());
    }

    /** Cards for these products, in this order. Two queries for the whole list, not two per product. */
    private List<ProductCard> cards(List<Product> list) {
        var ids = list.stream().map(Product::getId).toList();
        var byProduct = variants.findByProductIdInAndActiveTrueOrderByPrice(ids).stream()
                .collect(Collectors.groupingBy(Variant::getProductId));
        var firstImage = images.findByProductIdInOrderByPosition(ids).stream()
                .collect(Collectors.toMap(ProductImage::getProductId, ProductImage::getUrl, (a, b) -> a));
        Map<Long, double[]> stars = new java.util.HashMap<>();
        if (!ids.isEmpty()) {
            jdbc.sql("select product_id, avg(rating), count(*) from review where status = 'APPROVED' and product_id in (:ids) group by product_id")
                    .param("ids", ids).query((rs, i) -> { stars.put(rs.getLong(1), new double[] {rs.getDouble(2), rs.getInt(3)}); return 0; }).list();
        }
        return list.stream()
                .filter(p -> byProduct.containsKey(p.getId()))
                .map(p -> {
                    var all = byProduct.get(p.getId());
                    var v = all.stream().filter(x -> x.getStock() > 0).findFirst().orElse(all.getFirst());
                    var st = stars.get(p.getId());
                    return new ProductCard(p.getHandle(), p.getTitle(), firstImage.get(p.getId()),
                            v.getPrice(), v.getMrp(), v.discountPercent(), v.getStock() > 0, v.getId(), all.size(), p.getBrand(),
                            st == null ? null : Math.round(st[0] * 10) / 10.0, st == null ? 0 : (int) st[1]);
                }).toList();
    }

    public ProductDetail get(String handle) {
        var p = products.findActive(handle)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + handle));
        var ids = List.of(p.getId());
        var options = variants.findByProductIdInAndActiveTrueOrderByPrice(ids).stream()
                .map(v -> new VariantDto(v.getId(), v.getSku(), map(v.getOptionsJson()),
                        v.getPrice(), v.getMrp(), v.discountPercent(), v.getStock() > 0, v.getGtin()))
                .toList();
        var urls = images.findByProductIdInOrderByPosition(ids).stream().map(ProductImage::getUrl).toList();
        var c = p.getCategory();
        return new ProductDetail(p.getHandle(), p.getTitle(), p.getDescription(), p.getBrand(),
                new CategoryDto(c.getName(), c.getHandle()),
                json.readValue(p.getFeaturesJson(), new TypeReference<List<String>>() {}),
                map(p.getSpecificationsJson()), urls, options);
    }

    private Map<String, String> map(String value) {
        return json.readValue(value, new TypeReference<Map<String, String>>() {});
    }
}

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

    public CatalogService(ProductRepository products, VariantRepository variants,
                          ProductImageRepository images, CategoryRepository categories, JsonMapper json,
                          CollectionService collections) {
        this.products = products;
        this.variants = variants;
        this.images = images;
        this.categories = categories;
        this.json = json;
        this.collections = collections;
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
        var pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("id"));
        var inCollection = !collection.isBlank();
        // Hibernate dislikes an empty IN list, so a collection with no products gets an id that cannot exist
        var memberIds = inCollection ? collections.productIds(collection) : List.<Long>of();
        var found = products.search(q.strip(), category, brand, inCollection,
                memberIds.isEmpty() ? List.of(-1L) : memberIds, pageable);
        var ids = found.map(Product::getId).getContent();
        // Two queries for the whole page, instead of two per product
        var byProduct = variants.findByProductIdInAndActiveTrueOrderByPrice(ids).stream()
                .collect(Collectors.groupingBy(Variant::getProductId));
        var firstImage = images.findByProductIdInOrderByPosition(ids).stream()
                .collect(Collectors.toMap(ProductImage::getProductId, ProductImage::getUrl, (a, b) -> a));

        // inside a collection the shop's own order wins (a routine is cleanse, treat, moisturise, protect)
        var ordered = inCollection
                ? found.getContent().stream().sorted(java.util.Comparator.comparingInt(p -> memberIds.indexOf(p.getId()))).toList()
                : found.getContent();
        var cards = ordered.stream()
                .filter(p -> byProduct.containsKey(p.getId()))
                .map(p -> {
                    var all = byProduct.get(p.getId());
                    var v = all.stream().filter(x -> x.getStock() > 0).findFirst().orElse(all.getFirst());
                    return new ProductCard(p.getHandle(), p.getTitle(), firstImage.get(p.getId()),
                            v.getPrice(), v.getMrp(), v.discountPercent(), v.getStock() > 0, v.getId(), all.size(), p.getBrand());
                }).toList();
        return new ProductPage(cards, found.getNumber(), found.getTotalPages());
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

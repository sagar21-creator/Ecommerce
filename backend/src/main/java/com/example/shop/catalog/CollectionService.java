package com.example.shop.catalog;

import com.example.shop.catalog.CatalogDtos.CollectionDto;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Hand-picked groups of products, such as "New arrivals" or "Gift ideas". Managed from the admin panel later. */
@Service
public class CollectionService {
    private final JdbcClient jdbc;

    public CollectionService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Only collections that currently have at least one active product. The cover is the first product's picture. */
    @Cacheable("collections")
    public List<CollectionDto> list() {
        return jdbc.sql("""
                select c.name, c.handle,
                       (select i.url from collection_product cp
                          join product_image i on i.product_id = cp.product_id
                         where cp.collection_id = c.id order by cp.position, i.position limit 1) as image
                  from collection c
                 where c.active
                   and exists (select 1 from collection_product cp join product p on p.id = cp.product_id
                                where cp.collection_id = c.id and p.status = 'ACTIVE')
                 order by c.id
                """)
                .query((rs, n) -> new CollectionDto(rs.getString("name"), rs.getString("handle"), rs.getString("image")))
                .list();
    }

    public List<Long> productIds(String handle) {
        return jdbc.sql("""
                select cp.product_id from collection_product cp
                  join collection c on c.id = cp.collection_id
                 where c.handle = :h and c.active order by cp.position
                """).param("h", handle).query(Long.class).list();
    }
}

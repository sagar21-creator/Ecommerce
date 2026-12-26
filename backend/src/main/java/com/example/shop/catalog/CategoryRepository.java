package com.example.shop.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    /** Only categories that currently have something to buy. */
    @org.springframework.data.jpa.repository.Query("""
        select c from Category c
        where exists (select 1 from Product p where p.category = c and p.status = 'ACTIVE')
        order by c.id
        """)
    java.util.List<Category> withActiveProducts();
}

package com.example.shop.catalog;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @Query("""
        select p from Product p
        where p.status = 'ACTIVE'
          and (:category = '' or p.category.handle = :category)
          and (:brand = '' or p.brand = :brand)
          and p.title ilike concat('%', :q, '%')
          and (:inCollection = false or p.id in :ids)
        """)
    Page<Product> search(@Param("q") String q, @Param("category") String category, @Param("brand") String brand,
                         @Param("inCollection") boolean inCollection, @Param("ids") java.util.Collection<Long> ids,
                         Pageable pageable);

    @Query("select distinct p.brand from Product p where p.status = 'ACTIVE' and p.brand is not null order by p.brand")
    java.util.List<String> brands();

    @EntityGraph(attributePaths = "category")
    @Query("select p from Product p where p.handle = :handle and p.status = 'ACTIVE'")
    Optional<Product> findActive(@Param("handle") String handle);
}

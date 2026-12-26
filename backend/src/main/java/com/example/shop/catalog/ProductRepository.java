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
          and p.title ilike concat('%', :q, '%')
          and (:inCollection = false or p.id in :ids)
        """)
    Page<Product> search(@Param("q") String q, @Param("category") String category,
                         @Param("inCollection") boolean inCollection, @Param("ids") java.util.Collection<Long> ids,
                         Pageable pageable);

    @EntityGraph(attributePaths = "category")
    @Query("select p from Product p where p.handle = :handle and p.status = 'ACTIVE'")
    Optional<Product> findActive(@Param("handle") String handle);
}

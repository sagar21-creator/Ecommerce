package com.example.shop.catalog;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VariantRepository extends JpaRepository<Variant, Long> {
    List<Variant> findByProductIdInAndActiveTrueOrderByPrice(Collection<Long> productIds);
}

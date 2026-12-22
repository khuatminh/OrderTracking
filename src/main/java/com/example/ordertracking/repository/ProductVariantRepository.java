package com.example.ordertracking.repository;

import com.example.ordertracking.entity.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, String> {
    List<ProductVariant> findByProductIdInAndDeletedFalseOrderByCreatedAtAscIdAsc(Collection<String> productIds);

    boolean existsBySkuIgnoreCaseAndDeletedFalse(String sku);

    boolean existsBySkuIgnoreCaseAndDeletedFalseAndIdNot(String sku, String id);
}

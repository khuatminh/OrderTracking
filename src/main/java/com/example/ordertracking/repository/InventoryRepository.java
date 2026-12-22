package com.example.ordertracking.repository;

import com.example.ordertracking.entity.Inventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InventoryRepository extends JpaRepository<Inventory, String> {
    List<Inventory> findByProductVariantIdInAndDeletedFalseOrderByIdAsc(List<String> variantIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select i from Inventory i
            where i.productVariant.id in :variantIds and i.deleted = false
            order by i.productVariant.id, i.id
            """)
    List<Inventory> findStockForUpdate(@Param("variantIds") List<String> variantIds);
}

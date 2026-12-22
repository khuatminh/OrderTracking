package com.example.ordertracking.repository;

import com.example.ordertracking.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, String> {

    @EntityGraph(attributePaths = "category")
    Page<Product> findByDeletedFalse(Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Page<Product> findByCategoryIdAndDeletedFalse(String categoryId, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Optional<Product> findByIdAndDeletedFalse(String id);

    long countByDeletedFalse();

    @EntityGraph(attributePaths = "category")
    @Query("""
            select distinct p from Product p
            left join p.productVariants v
            where p.deleted = false
              and (lower(p.name) like %?#{escape([0])}% escape ?#{escapeCharacter()}
                   or (v.deleted = false and lower(v.sku) like %?#{escape([0])}% escape ?#{escapeCharacter()}))
            """)
    Page<Product> search(String keyword, Pageable pageable);

    @Query("""
            select v.product.id, sum(i.quantityInStock)
            from Inventory i
            join i.productVariant v
            where i.deleted = false and v.deleted = false and v.product.deleted = false
            group by v.product.id
            """)
    List<Object[]> sumStockPerProduct();

    @Query("""
            select coalesce(sum(v.price * i.quantityInStock), 0)
            from Inventory i join i.productVariant v
            where i.deleted = false
             and v.deleted = false and v.product.deleted = false
            """)
    long sumInventoryValue();
}

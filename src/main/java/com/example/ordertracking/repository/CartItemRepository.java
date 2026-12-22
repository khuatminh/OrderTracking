package com.example.ordertracking.repository;

import com.example.ordertracking.entity.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, String> {
    @EntityGraph(attributePaths = {
            "productVariant", "productVariant.product"
    })
    List<CartItem> findByCartIdAndDeletedFalseOrderByProductVariantIdAscIdAsc(String cartId);

    @EntityGraph(attributePaths = {"productVariant", "productVariant.product"})
    List<CartItem> findByCartIdAndIdInAndDeletedFalseOrderByProductVariantIdAscIdAsc(String cartId, List<String> itemIds);


    Optional<CartItem> findByIdAndCartIdAndDeletedFalse(String id, String cartId);

    /** Dòng giỏ đang có của biến thể này (dữ liệu cũ có thể có nhiều dòng: lấy dòng đầu). */
    Optional<CartItem> findFirstByCartIdAndProductVariantIdAndDeletedFalseOrderByIdAsc(String cartId, String variantId);
}

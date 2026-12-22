package com.example.ordertracking.repository;

import com.example.ordertracking.entity.OrderItem;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, String> {
    @EntityGraph(attributePaths = {"productVariant", "productVariant.product"})
    List<OrderItem> findByOrderIdAndDeletedFalseOrderByIdAsc(String orderId);

    /** Tổng số sản phẩm của nhiều đơn trong 1 query (GROUP BY), dùng cho các danh sách. */
    @Query("""
            select oi.order.id as orderId, sum(oi.quantity) as quantity from OrderItem oi
            where oi.order.id in :orderIds and oi.deleted = false
            group by oi.order.id
            """)
    List<OrderQuantity> sumQuantityByOrderIds(@Param("orderIds") Collection<String> orderIds);

    interface OrderQuantity {
        String getOrderId();

        Long getQuantity();
    }

    @EntityGraph(attributePaths = {"productVariant", "productVariant.product"})
    List<OrderItem> findByOrderIdInAndDeletedFalseOrderByIdAsc(Collection<String> orderIds);
}

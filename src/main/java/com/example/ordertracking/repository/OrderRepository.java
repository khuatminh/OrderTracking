package com.example.ordertracking.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Collection;
import com.example.ordertracking.entity.Order;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, String> {
    Optional<Order> findByIdAndUserUsernameAndDeletedFalseAndUserDeletedFalse(String id, String username);

    /** Dashboard: số đơn và tổng tiền theo từng trạng thái trong khoảng [start, end). */
    @Query("""
            select o.status as status, count(o) as orders, coalesce(sum(o.totalAmount), 0) as amount
            from Order o
            where o.deleted = false and o.createdAt >= :start and o.createdAt < :end
            group by o.status
            """)
    List<StatusSummary> summarizeByStatus(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    interface StatusSummary {
        String getStatus();

        Long getOrders();

        Long getAmount();
    }

    /** Đơn chờ shipper lấy hàng, cũ nhất trước. */
    List<Order> findByStatusAndDeletedFalseOrderByCreatedAtAscIdAsc(String status);

    /** SELECT ... FOR UPDATE: request khác muốn đổi trạng thái cùng đơn phải chờ transaction này xong. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.deleted = false")
    Optional<Order> findForUpdate(@Param("id") String id);

    List<Order> findAllByUserUsername(String username);

    /** Một query cho cả "đơn của tôi" (username) và trang quản lý của admin (username = null). */
    @Query("""
            select o from Order o
            where o.deleted = false and o.status in :statuses
              and (:username is null or o.user.username = :username)
              and (:keyword = '' or lower(o.id) like concat('%', :keyword, '%') escape '!'
                   or lower(o.recipientName) like concat('%', :keyword, '%') escape '!'
                   or o.recipientPhone like concat('%', :keyword, '%') escape '!')
            """)
    Page<Order> findOrders(@Param("username") String username, @Param("statuses") Collection<String> statuses,
            @Param("keyword") String keyword, Pageable pageable);

    @Query("select o.status as status, count(o) as orders, coalesce(sum(o.totalAmount), 0) as amount "
            + "from Order o where o.deleted = false and o.user.username = :username group by o.status")
    List<StatusSummary> summarizeByUser(@Param("username") String username);

    @Query("""
            select o from Order o join fetch o.user
            where o.deleted = false and o.status = :status and o.updatedAt >= :since
              and not exists (select n.id from OrderNotification n where n.order = o and n.type = :status)
            """)
    List<Order> findUnnotified(@Param("status") String status, @Param("since") LocalDateTime since);

    @Query("select count(i) from OrderItem i where i.order.user.username = :username and i.order.status = 'DELIVERED' "
            + "and i.productVariant.product.id = :productId and i.deleted = false and i.order.deleted = false")
    long countDeliveredItems(@Param("username") String username, @Param("productId") String productId);
}

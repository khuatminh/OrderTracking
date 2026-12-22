package com.example.ordertracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.ordertracking.entity.ReturnRequest;
import java.util.*;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, String> {
    boolean existsByOrderId(String orderId);

    @EntityGraph(attributePaths = {"order", "order.user"})
    Page<ReturnRequest> findByStatusInAndDeletedFalse(Collection<String> statuses, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReturnRequest r where r.id = :id and r.deleted = false")
    Optional<ReturnRequest> findForUpdate(@Param("id") String id);

    @Query("select r.status as status, count(r) as total, coalesce(sum(r.refundAmount), 0) as amount "
            + "from ReturnRequest r where r.deleted = false group by r.status")
    List<StatusSummary> summarize();

    interface StatusSummary {
        String getStatus();

        Long getTotal();

        Long getAmount();
    }
}

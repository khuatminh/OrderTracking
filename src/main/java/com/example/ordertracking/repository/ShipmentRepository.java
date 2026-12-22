package com.example.ordertracking.repository;

import com.example.ordertracking.entity.Shipment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, String> {
    /** Shipment duy nhất của đơn, nạp luôn carrier trong cùng query. */
    @EntityGraph(attributePaths = "carrier")
    Optional<Shipment> findByOrderIdAndDeletedFalse(String orderId);

    @EntityGraph(attributePaths = {"order", "carrier"})
    List<Shipment> findByShipperUsernameAndStatusInAndDeletedFalseOrderByCreatedAtAscIdAsc(
            String username, Collection<String> statuses);

    @Query("""
            select c.id as carrierId, c.name as carrierName, count(s) as shipments,
                   sum(case when s.status = 'FAILED' then 1 else 0 end) as failed
            from Shipment s join s.carrier c
            where s.deleted = false and s.createdAt >= :start and s.createdAt < :end
            group by c.id, c.name
            order by count(s) desc, c.name asc
            """)
    List<CarrierSummary> summarizeByCarrier(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    interface CarrierSummary {
        String getCarrierId();

        String getCarrierName();

        Long getShipments();

        Long getFailed();
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shipment s where s.id = :id and s.deleted = false")
    Optional<Shipment> findForUpdate(@Param("id") String id);

    @EntityGraph(attributePaths = "carrier")
    List<Shipment> findByOrderIdInAndDeletedFalse(Collection<String> orderIds);
}

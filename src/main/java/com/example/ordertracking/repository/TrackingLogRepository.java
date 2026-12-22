package com.example.ordertracking.repository;

import com.example.ordertracking.entity.TrackingLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrackingLogRepository extends JpaRepository<TrackingLog, String> {
    List<TrackingLog> findByShipmentIdAndDeletedFalseOrderByOccurredAtDescIdDesc(String shipmentId);

    @org.springframework.data.jpa.repository.Query("""
            select l from TrackingLog l join fetch l.shipment s join fetch s.order
            where l.deleted = false and s.shipper.username = :username and l.occurredAt >= :since
            order by l.occurredAt desc
            """)
    List<TrackingLog> findShipperLogs(@org.springframework.data.repository.query.Param("username") String username,
            @org.springframework.data.repository.query.Param("since") java.time.LocalDateTime since);
}

package com.example.ordertracking.repository;

import java.util.List;
import com.example.ordertracking.entity.Carrier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CarrierRepository extends JpaRepository<Carrier, String> {
    /** "Tự động chọn Carrier": lấy đơn vị đang hoạt động được thêm sớm nhất. */
    Optional<Carrier> findFirstByIsActiveTrueAndDeletedFalseOrderByCreatedAtAscIdAsc();

    List<Carrier> findByDeletedFalseOrderByCreatedAtAscIdAsc();

    boolean existsByCodeIgnoreCase(String code);
}

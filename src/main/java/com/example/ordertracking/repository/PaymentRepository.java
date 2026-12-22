package com.example.ordertracking.repository;

import java.util.Collection;
import com.example.ordertracking.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, String> {
    List<Payment> findByOrderIdAndDeletedFalseOrderByCreatedAtDescIdDesc(String orderId);

    List<Payment> findByOrderIdInAndDeletedFalse(Collection<String> orderIds);
}

package com.example.ordertracking.repository;

import com.example.ordertracking.entity.Cart;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, String> {
    Optional<Cart> findFirstByUserUsernameAndUserDeletedFalseAndDeletedFalseOrderByIdAsc(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Cart>findTopByUserUsernameAndUserDeletedFalseAndDeletedFalseOrderByIdAsc(String username);
}

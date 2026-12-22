package com.example.ordertracking.repository;

import com.example.ordertracking.entity.PasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PasswordResetToken t join fetch t.user where t.tokenHash = :hash and t.deleted = false")
    Optional<PasswordResetToken> findForUpdate(@Param("hash") String tokenHash);

    List<PasswordResetToken> findByUserIdAndUsedAtIsNullAndDeletedFalse(String userId);
}

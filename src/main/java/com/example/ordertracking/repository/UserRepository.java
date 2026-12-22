package com.example.ordertracking.repository;

import com.example.ordertracking.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {
    User findByUsername(String username);

    /** Khóa dòng user như một "mutex" riêng cho từng người: các thao tác giỏ của cùng 1 user chạy lần lượt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.username = :username and u.deleted = false")
    Optional<User> findForUpdate(@Param("username") String username);

    /** Username là duy nhất kể cả tài khoản đã xóa mềm (Spring Security tra theo username). */
    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCaseAndDeletedFalse(String email);

    boolean existsByPhoneAndDeletedFalse(String phone);

    Optional<User> findFirstByEmailIgnoreCaseAndDeletedFalseOrderByCreatedAtAsc(String email);

    /** Đăng nhập bằng username, email hoặc số điện thoại. Có thể trả nhiều dòng nếu dữ liệu cũ trùng SĐT. */
    @Query("""
            select u from User u
            where u.deleted = false
              and (lower(u.username) = lower(:login) or lower(u.email) = lower(:login) or u.phone = :login)
            """)
    List<User> findLoginCandidates(@Param("login") String login);
}

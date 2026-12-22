package com.example.ordertracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.ordertracking.entity.Review;
import java.util.*;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.*;

public interface ReviewRepository extends JpaRepository<Review, String> {
    @EntityGraph(attributePaths = "user")
    Page<Review> findByProductIdAndDeletedFalse(String productId, Pageable pageable);

    @Query("select avg(r.rating) from Review r where r.product.id = :productId and r.deleted = false")
    Double averageRating(@Param("productId") String productId);

    boolean existsByProductIdAndUserUsername(String productId, String username);
}

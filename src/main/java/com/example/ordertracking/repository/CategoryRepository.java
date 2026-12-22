package com.example.ordertracking.repository;

import com.example.ordertracking.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, String> {
    Optional<Category> findByIdAndDeletedFalse(String id);
}

package com.example.ordertracking.dto.catalog;

import com.example.ordertracking.dto.PageResponse;
import java.time.LocalDateTime;

public record ReviewsResponse(double average, PageResponse<Item> reviews) {

    public record Item(String author, int rating, String comment, LocalDateTime createdAt) {
    }
}

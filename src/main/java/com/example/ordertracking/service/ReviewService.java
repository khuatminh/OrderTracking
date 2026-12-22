package com.example.ordertracking.service;

import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.catalog.ReviewsResponse;
import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.*;
import com.example.ordertracking.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ReviewService {
    private final ReviewRepository reviews;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public ReviewsResponse list(String productId, int page, int size) {
        Page<Review> result = reviews.findByProductIdAndDeletedFalse(productId, PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 50), Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        Double average = reviews.averageRating(productId);
        return new ReviewsResponse(average == null ? 0 : Math.round(average * 10) / 10.0,
                PageResponse.of(result, result.getContent().stream().map(ReviewService::item).toList()));
    }

    public ReviewsResponse.Item create(String productId, int rating, String comment) {
        String username = SecurityUtils.getCurrentUsername();
        Product product = products.findByIdAndDeletedFalse(productId)
                .orElseThrow(() -> ApplicationErrors.PRODUCT_NOT_FOUND);
        if (orders.countDeliveredItems(username, productId) == 0
                || reviews.existsByProductIdAndUserUsername(productId, username)) {
            throw ApplicationErrors.REVIEW_NOT_ALLOWED;
        }
        Review review = new Review();
        review.setProduct(product);
        review.setUser(users.findByUsername(username));
        review.setRating(rating);
        review.setComment(comment == null ? null : comment.trim());
        return item(reviews.save(review));
    }

    private static ReviewsResponse.Item item(Review r) {
        return new ReviewsResponse.Item(r.getUser().getName(), r.getRating(), r.getComment(), r.getCreatedAt());
    }
}

package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.catalog.ReviewsResponse;
import com.example.ordertracking.dto.product.*;
import com.example.ordertracking.repository.CategoryRepository;
import com.example.ordertracking.service.ProductAdminService;
import com.example.ordertracking.service.ReviewService;

/** API công khai cho trang mua sắm; dùng lại service sản phẩm của admin. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class CatalogController {
    private final ProductAdminService products;
    private final CategoryRepository categories;
    private final ReviewService reviews;

    public record CategoryItem(String id, String name, String description) {
    }

    public record ReviewBody(@NotNull @Min(1) @Max(5) Integer rating, @Size(max = 1000) String comment) {
    }

    @GetMapping("/categories")
    public BaseResponse<List<CategoryItem>> categories() {
        return BaseResponse.ofSuccess(categories.findAll().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()))
                .map(c -> new CategoryItem(c.getId(), c.getName(), c.getDescription()))
                .sorted(Comparator.comparing(CategoryItem::name))
                .toList());
    }

    @GetMapping("/products")
    public BaseResponse<PageResponse<ProductSummaryResponse>> list(
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return BaseResponse.ofSuccess(products.filter(categoryId, keyword, null, page, size));
    }

    @GetMapping("/products/{id}")
    public BaseResponse<ProductDetailResponse> detail(@PathVariable String id) {
        return BaseResponse.ofSuccess(products.getDetail(id));
    }

    @GetMapping("/products/{id}/inventory")
    public BaseResponse<List<ProductVariantResponse>> inventory(@PathVariable String id) {
        return BaseResponse.ofSuccess(products.getDetail(id).getVariants());
    }

    @GetMapping("/products/{id}/reviews")
    public BaseResponse<ReviewsResponse> reviews(@PathVariable String id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "3") int size) {
        return BaseResponse.ofSuccess(reviews.list(id, page, size));
    }

    @PostMapping("/products/{id}/reviews")
    public ResponseEntity<BaseResponse<ReviewsResponse.Item>> review(
            @PathVariable String id, @Valid @RequestBody ReviewBody body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(reviews.create(id, body.rating(), body.comment())));
    }
}

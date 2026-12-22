package com.example.ordertracking.dto.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@AllArgsConstructor
public class ProductDetailResponse {
    private final String id;
    private final String name;
    private final String sku;
    private final String categoryId;
    private final String categoryName;
    private final long price;
    private final long stock;
    private final long totalStock;
    private final String stockStatus;
    private final String description;
    private final String thumbnail;
    private final List<String> images;
    private final List<ProductVariantResponse> variants;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;
    /** FE giữ giá trị này khi mở form và gửi lại khi bấm "Lưu thay đổi". */
    private final Long version;
}

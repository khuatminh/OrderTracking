package com.example.ordertracking.dto.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ProductSummaryResponse {
    private final String id;
    private final String name;
    private final String sku;
    private final String categoryId;
    private final String categoryName;
    private final String thumbnail;
    private final long price;
    private final long stock;
    private final String stockStatus;
}

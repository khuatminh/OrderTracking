package com.example.ordertracking.dto.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ProductVariantResponse {
    private final String id;
    private final String name;
    private final String sku;
    private final long price;
    private final String color;
    private final String size;
    private final long stock;
}

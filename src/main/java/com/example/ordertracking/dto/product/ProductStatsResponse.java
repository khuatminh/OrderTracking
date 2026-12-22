package com.example.ordertracking.dto.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** Các thẻ thống kê: tổng giá trị tồn kho, tổng sản phẩm, sắp hết hàng. */
@Getter
@AllArgsConstructor
public class ProductStatsResponse {
    private final long totalInventoryValue;
    private final long totalProducts;
    private final long totalStock;
    private final long lowStockProducts;
    private final long outOfStockProducts;
    private final int lowStockThreshold;
    private final String currency;
}

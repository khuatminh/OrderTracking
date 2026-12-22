package com.example.ordertracking.service;

import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.product.*;
import org.hibernate.query.Page;

public interface ProductAdminService {
    ProductDetailResponse create(ProductRequest request);

    ProductStatsResponse getStats();

    PageResponse<ProductSummaryResponse> list(String categoryId, int page, int size);

    ProductDetailResponse getDetail(String productId);

    ProductDetailResponse update(String productId, ProductUpdateRequest request);

    PageResponse<ProductSummaryResponse> search(String keyword, int page, int size);

    PageResponse<ProductSummaryResponse> filter(String categoryId, String keyword, StockStatus stockStatus, int page, int size);
    byte[] exportCsv(String categoryId, String keyword, StockStatus stockStatus);
}

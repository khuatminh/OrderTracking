package com.example.ordertracking.dto.order;

import java.time.LocalDateTime;
import java.util.List;

public record OrderSummaryResponse(String id, String status, LocalDateTime createdAt, long totalAmount,
        int totalQuantity, String recipientName, String recipientPhone, String shippingAddress,
        String paymentMethod, String paymentStatus, String carrierName, String shipmentStatus,
        List<Line> items) {

    public record Line(String productId, String productVariantId, String name, String variantName, String sku,
            String thumbnail, int quantity, long unitPrice, long stock) {
    }
}

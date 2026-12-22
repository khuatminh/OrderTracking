package com.example.ordertracking.dto.shipper;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Một đơn trong hàng đợi chờ lấy hàng. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PendingOrderResponse {
    private String orderId;
    private String recipientName;
    private String recipientPhone;
    private String shippingAddress;
    private long totalAmount;
    private long totalQuantity;
    private LocalDateTime createdAt;
}

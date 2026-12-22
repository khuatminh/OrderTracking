package com.example.ordertracking.dto.shipper;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Kiện hàng shipper đang giữ, kèm thông tin người nhận để giao. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentResponse {
    private String id;
    private String trackingNumber;
    private String status;
    private String carrierName;
    private String orderId;
    private String orderStatus;
    private String recipientName;
    private String recipientPhone;
    private String shippingAddress;
    private long totalAmount;
    private long totalQuantity;
    private LocalDateTime shippedAt;
    private LocalDateTime estimatedDeliveryAt;
    private LocalDateTime deliveredAt;
    private String proofPhotoUrl;
    private String signatureUrl;
}

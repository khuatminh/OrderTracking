package com.example.ordertracking.dto.order;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderDetailResponse {
    private String id;
    private String status;
    private LocalDateTime createdAt;
    private String currency;
    private long subtotalAmount;
    private long discountAmount;
    private long shippingFee;
    private long totalAmount;
    private String recipientName;
    private String recipientPhone;
    private String shippingAddress;
    private int totalQuantity;
    private List<OrderItemResponse> items;
    private List<PaymentResponse> payments;
}

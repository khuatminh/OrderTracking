package com.example.ordertracking.dto.cart;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderResponse {
    private String id;
    private String status;
    private String currency;
    private long subtotalAmount;
    private long discountAmount;
    private long shippingFee;
    private long totalAmount;
    private String recipientName;
    private String recipientPhone;
    private String shippingAddress;
}

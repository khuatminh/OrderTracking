package com.example.ordertracking.dto.cart;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CartResponse {
    private String id;
    private String currency;
    private List<CartItemResponse> items;
    private long subtotalAmount;
    private long discountAmount;
    private long shippingFee;
    private long totalAmount;
    private boolean canCheckout;
    private List<String> errors;
}

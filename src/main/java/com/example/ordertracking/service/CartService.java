package com.example.ordertracking.service;

import com.example.ordertracking.dto.cart.AddCartItemRequest;
import com.example.ordertracking.dto.cart.CartResponse;
import com.example.ordertracking.dto.cart.CartSelectionRequest;
import com.example.ordertracking.dto.cart.CheckoutRequest;
import com.example.ordertracking.dto.cart.OrderResponse;

public interface CartService {
    CartResponse getCart();

    CartResponse calculate(CartSelectionRequest request);

    CartResponse addItem(AddCartItemRequest request);

    CartResponse updateQuantity(String itemId, int quantity);

    CartResponse removeItem(String itemId);

    OrderResponse checkout(CheckoutRequest request);
}

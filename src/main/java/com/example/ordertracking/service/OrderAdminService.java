package com.example.ordertracking.service;

import com.example.ordertracking.dto.cart.OrderResponse;

public interface OrderAdminService {
    OrderResponse confirm(String orderId);

    OrderResponse reject(String orderId);
}

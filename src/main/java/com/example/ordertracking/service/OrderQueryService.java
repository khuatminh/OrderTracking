package com.example.ordertracking.service;

import com.example.ordertracking.dto.order.OrderDetailResponse;
import com.example.ordertracking.dto.order.OrderTrackingResponse;

import java.util.List;

public interface OrderQueryService {
    OrderDetailResponse getMyOrder(String orderId);

    OrderTrackingResponse getMyOrderTracking(String orderId);

}


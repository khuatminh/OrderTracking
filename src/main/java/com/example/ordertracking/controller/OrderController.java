package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import com.example.ordertracking.dto.cart.OrderResponse;
import com.example.ordertracking.dto.order.OrderDetailResponse;
import com.example.ordertracking.dto.order.OrderTrackingResponse;
import com.example.ordertracking.service.OrderQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.example.ordertracking.dto.order.MyOrdersResponse;
import com.example.ordertracking.service.OrderListService;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderQueryService service;
    private final OrderListService orderList;

    @GetMapping("/{orderId}")
    public ResponseEntity<BaseResponse<OrderDetailResponse>> detail(@PathVariable String orderId) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(service.getMyOrder(orderId)));
    }

    @GetMapping("/{orderId}/tracking")
    public ResponseEntity<BaseResponse<OrderTrackingResponse>> tracking(@PathVariable String orderId) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(service.getMyOrderTracking(orderId)));
    }

    @GetMapping
    public ResponseEntity<BaseResponse<MyOrdersResponse>> myOrders(
            @RequestParam(required = false) List<String> status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(orderList.myOrders(status, page, size)));
    }
}

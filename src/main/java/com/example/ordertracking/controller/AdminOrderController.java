package com.example.ordertracking.controller;

import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.order.OrderSummaryResponse;
import com.example.ordertracking.service.OrderListService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.example.ordertracking.dto.BaseResponse;
import com.example.ordertracking.dto.cart.OrderResponse;
import com.example.ordertracking.service.OrderAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/orders")
public class AdminOrderController {
    private final OrderAdminService orderAdminService;
    private final OrderListService orderList;

    @PatchMapping("/{orderId}/confirm")
    public ResponseEntity<BaseResponse<OrderResponse>> confirm(@PathVariable String orderId) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(orderAdminService.confirm(orderId)));
    }

    @PatchMapping("/{orderId}/reject")
    public ResponseEntity<BaseResponse<OrderResponse>> reject(@PathVariable String orderId) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(orderAdminService.reject(orderId)));
    }

    @GetMapping
    public ResponseEntity<BaseResponse<PageResponse<OrderSummaryResponse>>> list(
            @RequestParam(required = false) List<String> status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(orderList.search(null, status, keyword, page, size)));
    }
}

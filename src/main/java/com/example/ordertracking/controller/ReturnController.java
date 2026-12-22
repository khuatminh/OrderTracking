package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.returns.*;
import com.example.ordertracking.entity.ReturnStatus;
import com.example.ordertracking.service.ReturnService;

@RestController
@RequiredArgsConstructor
public class ReturnController {
    private final ReturnService service;

    public record ReasonBody(@NotBlank(message = "Vui lòng nhập lý do") @Size(max = 500) String reason) {
    }

    public record StatusBody(@NotNull ReturnStatus status) {
    }

    @PostMapping("/api/orders/{orderId}/returns")
    public ResponseEntity<BaseResponse<ReturnResponse>> request(
            @PathVariable String orderId, @Valid @RequestBody ReasonBody body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(service.request(orderId, body.reason())));
    }

    @GetMapping("/api/admin/returns")
    public BaseResponse<PageResponse<ReturnResponse>> list(@RequestParam(required = false) ReturnStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return BaseResponse.ofSuccess(service.list(status, page, size));
    }

    @GetMapping("/api/admin/returns/stats")
    public BaseResponse<ReturnStatsResponse> stats() {
        return BaseResponse.ofSuccess(service.stats());
    }

    @PatchMapping("/api/admin/returns/{id}")
    public BaseResponse<ReturnResponse> move(@PathVariable String id, @Valid @RequestBody StatusBody body) {
        return BaseResponse.ofSuccess(service.move(id, body.status()));
    }
}

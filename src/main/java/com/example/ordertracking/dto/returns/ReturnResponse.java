package com.example.ordertracking.dto.returns;

import com.example.ordertracking.entity.ReturnRequest;
import java.time.LocalDateTime;

public record ReturnResponse(String id, String orderId, String customerName, String origin, String reason,
        String status, long refundAmount, LocalDateTime createdAt) {

    public static ReturnResponse of(ReturnRequest r) {
        return new ReturnResponse(r.getId(), r.getOrder().getId(), r.getOrder().getRecipientName(), r.getOrigin(),
                r.getReason(), r.getStatus(), r.getRefundAmount(), r.getCreatedAt());
    }
}

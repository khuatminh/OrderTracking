package com.example.ordertracking.dto.order;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Một mốc trên timeline "Hành trình đơn hàng". */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TrackingEventResponse {
    private String status;
    private String location;
    private String note;
    /** Người/hệ thống ghi nhận mốc này (tracking_logs.created_by). */
    private String actor;
    private LocalDateTime occurredAt;
}

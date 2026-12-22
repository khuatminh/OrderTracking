package com.example.ordertracking.dto.order;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class OrderTrackingResponse {
    private String orderId;
    private String orderStatus;

    private String trackingNumber;
    private String shipmentStatus;
    private String carrierName;
    private String carrierCode;
    private String carrierPhone;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime estimatedDeliveryAt;
    private Long daysRemaining;
    private String currentLocation;
    private List<TrackingEventResponse> timeline;
}

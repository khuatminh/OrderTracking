package com.example.ordertracking.dto.returns;

import java.util.Map;

public record ReturnStatsResponse(long activeReturns, long awaitingInspection, long totalRefunds,
        Map<String, Long> byStatus) {
}

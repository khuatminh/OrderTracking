package com.example.ordertracking.dto.dashboard;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Số liệu dashboard admin trong khoảng [from, to] (tính theo ngày tạo đơn / shipment). */
@Getter
@Setter
@NoArgsConstructor
public class DashboardStatsResponse {
    private LocalDate from;
    private LocalDate to;
    private String currency = "VND";

    private long totalOrders;
    /** Đủ mọi trạng thái của OrderStatus, trạng thái không có đơn = 0. */
    private Map<String, Long> ordersByStatus;

    /** Tổng tiền các đơn DELIVERED. */
    private long revenue;
    /** Doanh thu của khoảng liền trước, cùng số ngày. */
    private long previousRevenue;
    /** % thay đổi so với kỳ trước, 1 chữ số thập phân; null khi kỳ trước = 0 (không chia được). */
    private BigDecimal revenueGrowthPercent;

    private long totalShipments;
    private long failedShipments;
    /** failedShipments / totalShipments × 100; 0 khi chưa có shipment. */
    private BigDecimal failureRatePercent;

    private List<CarrierShareResponse> carriers;
}

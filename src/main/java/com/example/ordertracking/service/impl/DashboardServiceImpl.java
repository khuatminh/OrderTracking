package com.example.ordertracking.service.impl;

import com.example.ordertracking.dto.dashboard.CarrierShareResponse;
import com.example.ordertracking.dto.dashboard.DashboardStatsResponse;
import com.example.ordertracking.entity.OrderStatus;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.OrderRepository;
import com.example.ordertracking.repository.ShipmentRepository;
import com.example.ordertracking.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {
    private static final long MAX_DAYS = 366;

    private final OrderRepository orderRepository;
    private final ShipmentRepository shipmentRepository;

    @Override
    public DashboardStatsResponse stats(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now();
        if (to == null) {
            to = today;
        }
        if (from == null) {
            from = to.withDayOfMonth(1);
        }
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days < 1 || days > MAX_DAYS) {
            throw ApplicationErrors.DATE_RANGE_INVALID;
        }

        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        LocalDateTime previousStart = start.minusDays(days);

        DashboardStatsResponse response = new DashboardStatsResponse();
        response.setFrom(from);
        response.setTo(to);
        fillOrders(response, start, end);
        response.setPreviousRevenue(revenue(previousStart, start));
        response.setRevenueGrowthPercent(growth(response.getRevenue(), response.getPreviousRevenue()));
        fillCarriers(response, start, end);
        return response;
    }

    private void fillOrders(DashboardStatsResponse response, LocalDateTime start, LocalDateTime end) {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            byStatus.put(status.name(), 0L);
        }
        long total = 0;
        long revenue = 0;
        for (OrderRepository.StatusSummary row : orderRepository.summarizeByStatus(start, end)) {
            // merge: giữ cả trạng thái lạ trong DB (không thuộc enum) để tổng luôn khớp.
            byStatus.merge(row.getStatus(), row.getOrders(), Long::sum);
            total += row.getOrders();
            if (OrderStatus.DELIVERED.name().equals(row.getStatus())) {
                revenue = row.getAmount();
            }
        }
        response.setOrdersByStatus(byStatus);
        response.setTotalOrders(total);
        response.setRevenue(revenue);
    }

    private long revenue(LocalDateTime start, LocalDateTime end) {
        for (OrderRepository.StatusSummary row : orderRepository.summarizeByStatus(start, end)) {
            if (OrderStatus.DELIVERED.name().equals(row.getStatus())) {
                return row.getAmount();
            }
        }
        return 0;
    }

    private void fillCarriers(DashboardStatsResponse response, LocalDateTime start, LocalDateTime end) {
        List<ShipmentRepository.CarrierSummary> rows = shipmentRepository.summarizeByCarrier(start, end);
        long total = 0;
        long failed = 0;
        for (ShipmentRepository.CarrierSummary row : rows) {
            total += row.getShipments();
            failed += row.getFailed();
        }
        List<CarrierShareResponse> carriers = new ArrayList<>();
        for (ShipmentRepository.CarrierSummary row : rows) {
            carriers.add(new CarrierShareResponse(row.getCarrierId(), row.getCarrierName(),
                    row.getShipments(), row.getFailed(), percent(row.getShipments(), total)));
        }
        response.setCarriers(carriers);
        response.setTotalShipments(total);
        response.setFailedShipments(failed);
        response.setFailureRatePercent(percent(failed, total));
    }

    static BigDecimal percent(long part, long whole) {
        if (whole == 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        return BigDecimal.valueOf(part).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(whole), 1, RoundingMode.HALF_UP);
    }

    static BigDecimal growth(long current, long previous) {
        if (previous == 0) {
            return null;
        }
        return BigDecimal.valueOf(current - previous).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(previous), 1, RoundingMode.HALF_UP);
    }
}

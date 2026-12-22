package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import com.example.ordertracking.repository.TrackingLogRepository;
import com.example.ordertracking.security.SecurityUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequiredArgsConstructor
public class ShipperSummaryController {
    private final TrackingLogRepository logs;

    public record Event(String status, String orderId, String location, String note, LocalDateTime occurredAt) {
    }

    /** efficiency = % giao thành công trong hôm nay; null khi chưa kết thúc đơn nào. */
    public record Summary(long done, long failed, Integer efficiency, List<Event> timeline) {
    }

    @GetMapping("/api/shipper/summary")
    @Transactional(readOnly = true)
    public BaseResponse<Summary> summary() {
        List<Event> timeline = logs
                .findShipperLogs(SecurityUtils.getCurrentUsername(), LocalDate.now().atStartOfDay()).stream()
                .map(l -> new Event(l.getStatus(), l.getShipment().getOrder().getId(), l.getLocation(), l.getNote(),
                        l.getOccurredAt()))
                .toList();
        long done = timeline.stream().filter(e -> "DELIVERED".equals(e.status())).count();
        long failed = timeline.stream().filter(e -> "FAILED".equals(e.status())).count();
        Integer efficiency = done + failed == 0 ? null : (int) Math.round(done * 100.0 / (done + failed));
        return BaseResponse.ofSuccess(new Summary(done, failed, efficiency, timeline));
    }
}

package com.example.ordertracking.service;

import com.example.ordertracking.dto.dashboard.DashboardStatsResponse;

import java.time.LocalDate;

public interface DashboardService {
    DashboardStatsResponse stats(LocalDate from, LocalDate to);
}

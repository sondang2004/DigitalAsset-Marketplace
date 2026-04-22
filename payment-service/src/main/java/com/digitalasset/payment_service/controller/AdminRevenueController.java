package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.DailyRevenueResponse;
import com.digitalasset.payment_service.dto.response.RevenueStatsAdminResponse;
import com.digitalasset.payment_service.service.AdminRevenueService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/revenue")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminRevenueController {
    private final AdminRevenueService adminRevenueService;

    @GetMapping("/stats")
    public ApiResponse<RevenueStatsAdminResponse> getRevenueStats() {
        return ApiResponse.success(adminRevenueService.getRevenueStats());
    }

    @GetMapping("/daily")
    public ApiResponse<List<DailyRevenueResponse>> getDailyRevenue(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(adminRevenueService.getDailyRevenue(startDate, endDate));
    }
}

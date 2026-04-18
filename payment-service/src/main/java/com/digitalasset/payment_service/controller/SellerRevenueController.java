package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.DailyRevenueResponse;
import com.digitalasset.payment_service.dto.response.RevenueStatsResponse;
import com.digitalasset.payment_service.service.SellerRevenueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/seller")
@RequiredArgsConstructor
public class SellerRevenueController {
    private final SellerRevenueService sellerRevenueService;

    @GetMapping("/revenue/stats")
    public ResponseEntity<ApiResponse<RevenueStatsResponse>> getRevenueStats(
            @RequestParam UUID sellerId,
            @RequestParam(defaultValue = "MONTH") String period,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        try {
            RevenueStatsResponse stats = sellerRevenueService.getRevenueStats(sellerId, period, startDate, endDate);
            return ResponseEntity.ok(ApiResponse.success(stats));
        } catch (Exception e) {
            log.error("Error getting revenue stats", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/revenue/daily")
    public ResponseEntity<ApiResponse<List<DailyRevenueResponse>>> getDailyRevenue(
            @RequestParam UUID sellerId,
            @RequestParam int year,
            @RequestParam int month) {
        try {
            List<DailyRevenueResponse> dailyRevenue = sellerRevenueService.getDailyRevenue(sellerId, year, month);
            return ResponseEntity.ok(ApiResponse.success(dailyRevenue));
        } catch (Exception e) {
            log.error("Error getting daily revenue", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

//    @GetMapping("/revenue/{sellerId}")
//    public ResponseEntity<ApiResponse<SellerRevenueResponse>> getSellerRevenue(
//            @PathVariable UUID sellerId,
//            @AuthenticationPrincipal Jwt jwt) {
//
//        if (!sellerId.toString().equals(jwt.getSubject())) {
//            return ResponseEntity.status(HttpStatus.FORBIDDEN)
//                    .body(ApiResponse.error("You do not have permission to access revenue for this seller"));
//        }
//
//        try {
//            SellerRevenueResponse revenue = sellerRevenueService.getSellerRevenue(sellerId);
//            return ResponseEntity.ok(ApiResponse.success(revenue));
//        } catch (Exception e) {
//            log.error("Error getting seller revenue", e);
//            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
//        }
//    }
//
//    @GetMapping("/revenue/{sellerId}/history")
//    public ResponseEntity<ApiResponse<List<SellerRevenueResponse>>> getRevenueHistory(
//            @PathVariable UUID sellerId,
//            @AuthenticationPrincipal Jwt jwt) {
//
//        if (!sellerId.toString().equals(jwt.getSubject())) {
//            return ResponseEntity.status(HttpStatus.FORBIDDEN)
//                    .body(ApiResponse.error("You do not have permission to access revenue history for this seller"));
//        }
//
//        try {
//            List<SellerRevenueResponse> history = sellerRevenueService.getRevenueHistory(sellerId);
//            return ResponseEntity.ok(ApiResponse.success(history));
//        } catch (Exception e) {
//            log.error("Error getting seller revenue history", e);
//            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
//        }
//    }
}

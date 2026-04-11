package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.SellerStatsResponse;
import com.digitalasset.payment_service.service.SellerStatsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/seller")
@RequiredArgsConstructor
public class SellerStatsController {
    private final SellerStatsService sellerStatsService;

    @GetMapping("/stats/{sellerId}")
    public ResponseEntity<ApiResponse<SellerStatsResponse>> getSellerStats(
            @PathVariable UUID sellerId) {
        try {
            SellerStatsResponse stats = sellerStatsService.getSellerStats(sellerId);
            ApiResponse<SellerStatsResponse> response = ApiResponse.<SellerStatsResponse>builder()
                    .code(200)
                    .message("Success")
                    .result(stats)
                    .build();
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting seller stats", e);
            ApiResponse<SellerStatsResponse> response = ApiResponse.<SellerStatsResponse>builder()
                    .code(500)
                    .message("Failed to fetch seller stats: " + e.getMessage())
                    .result(null)
                    .build();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }
}

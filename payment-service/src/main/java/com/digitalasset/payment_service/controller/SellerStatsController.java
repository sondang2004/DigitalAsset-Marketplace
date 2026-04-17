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

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@Slf4j
@RestController
@RequestMapping("/api/v1/seller")
@RequiredArgsConstructor
public class SellerStatsController {
    private final SellerStatsService sellerStatsService;

    @GetMapping("/stats/{sellerId}")
    public ResponseEntity<ApiResponse<SellerStatsResponse>> getSellerStats(
            @PathVariable UUID sellerId,
            @AuthenticationPrincipal Jwt jwt) {
        
        if (!sellerId.toString().equals(jwt.getSubject())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.<SellerStatsResponse>builder()
                            .code(403)
                            .message("You do not have permission to access stats for this seller")
                            .build());
        }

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

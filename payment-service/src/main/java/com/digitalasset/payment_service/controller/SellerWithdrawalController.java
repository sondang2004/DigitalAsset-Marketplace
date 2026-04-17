package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.entity.WithdrawalRequest;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.WithdrawalResponse;
import com.digitalasset.payment_service.service.SellerWithdrawalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@Slf4j
@RestController
@RequestMapping("/api/v1/seller")
@RequiredArgsConstructor
public class SellerWithdrawalController {
    private final SellerWithdrawalService sellerWithdrawalService;

    @PostMapping("/withdrawals")
    public ResponseEntity<ApiResponse<WithdrawalResponse>> requestWithdrawal(
            @RequestParam UUID sellerId,
            @RequestBody WithdrawalRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        
        if (!sellerId.toString().equals(jwt.getSubject())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("You do not have permission to request withdrawal for this seller"));
        }

        try {
            WithdrawalResponse withdrawal = sellerWithdrawalService.requestWithdrawal(sellerId, request);
            return ResponseEntity.ok(ApiResponse.success(withdrawal));
        } catch (Exception e) {
            log.error("Error requesting withdrawal", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/withdrawals")
    public ResponseEntity<ApiResponse<Page<WithdrawalResponse>>> getWithdrawalHistory(
            @RequestParam UUID sellerId,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        
        if (!sellerId.toString().equals(jwt.getSubject())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("You do not have permission to access withdrawal history for this seller"));
        }

        try {
            Page<WithdrawalResponse> history = sellerWithdrawalService.getWithdrawalHistory(sellerId, pageable);
            return ResponseEntity.ok(ApiResponse.success(history));
        } catch (Exception e) {
            log.error("Error getting withdrawal history", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}

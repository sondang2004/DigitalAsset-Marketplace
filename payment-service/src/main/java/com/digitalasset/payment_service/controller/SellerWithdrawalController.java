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

@Slf4j
@RestController
@RequestMapping("/api/v1/seller")
@RequiredArgsConstructor
public class SellerWithdrawalController {
    private final SellerWithdrawalService sellerWithdrawalService;

    @PostMapping("/withdrawals")
    public ResponseEntity<ApiResponse<WithdrawalResponse>> requestWithdrawal(
            @RequestParam UUID sellerId,
            @RequestBody WithdrawalRequest request) {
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
            @PageableDefault(size = 20) Pageable pageable) {
        try {
            Page<WithdrawalResponse> history = sellerWithdrawalService.getWithdrawalHistory(sellerId, pageable);
            return ResponseEntity.ok(ApiResponse.success(history));
        } catch (Exception e) {
            log.error("Error getting withdrawal history", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}

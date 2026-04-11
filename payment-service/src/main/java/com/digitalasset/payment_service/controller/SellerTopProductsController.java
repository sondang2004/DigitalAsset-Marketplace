package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.TopProductResponse;
import com.digitalasset.payment_service.service.SellerTopProductsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/seller")
@RequiredArgsConstructor
public class SellerTopProductsController {
    private final SellerTopProductsService sellerTopProductsService;

    @GetMapping("/top-products")
    public ResponseEntity<ApiResponse<List<TopProductResponse>>> getTopProducts(
            @RequestParam UUID sellerId,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(required = false) String period) {
        try {
            List<TopProductResponse> topProducts = sellerTopProductsService.getTopProducts(sellerId, limit, period);
            return ResponseEntity.ok(ApiResponse.success(topProducts));
        } catch (Exception e) {
            log.error("Error getting top products", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}

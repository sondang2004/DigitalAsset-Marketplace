package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.TopProductResponse;
import com.digitalasset.payment_service.service.TopProductsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/public/products")
@RequiredArgsConstructor
public class TopProductsController {
    private final TopProductsService topProductsService;

    @GetMapping("/top-selling")
    public ResponseEntity<ApiResponse<List<TopProductResponse>>> getTopSellingProducts(
            @RequestParam(defaultValue = "10") int limit) {
        try {
            List<TopProductResponse> topProducts = topProductsService.getTopSellingProducts(limit);
            return ResponseEntity.ok(ApiResponse.success(topProducts));
        } catch (Exception e) {
            log.error("Error getting top selling products", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}

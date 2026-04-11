package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.RecommendationResponse;
import com.digitalasset.product_service.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/recommendations")
@RequiredArgsConstructor
public class RecommendationController {
    private final RecommendationService recommendationService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<RecommendationResponse>>> getRecommendations(
            @RequestParam(defaultValue = "10") int limit) {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String userId = auth.getName();

            List<RecommendationResponse> recommendations =
                    recommendationService.getRecommendations(userId, limit);

            ApiResponse<List<RecommendationResponse>> response = ApiResponse.<List<RecommendationResponse>>builder()
                    .code(200)
                    .message("Success")
                    .result(recommendations)
                    .build();

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error getting recommendations", e);

            ApiResponse<List<RecommendationResponse>> response = ApiResponse.<List<RecommendationResponse>>builder()
                    .code(500)
                    .message("Failed to fetch recommendations: " + e.getMessage())
                    .result(null)
                    .build();

            return ResponseEntity.badRequest().body(response);
        }
    }

    @GetMapping("/popular")
    public ResponseEntity<ApiResponse<List<RecommendationResponse>>> getPopularProducts(
            @RequestParam(defaultValue = "10") int limit) {
        try {
            List<RecommendationResponse> popular =
                    recommendationService.getPopularProducts(limit);

            ApiResponse<List<RecommendationResponse>> response = ApiResponse.<List<RecommendationResponse>>builder()
                    .code(200)
                    .message("Success")
                    .result(popular)
                    .build();

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error getting popular products", e);

            ApiResponse<List<RecommendationResponse>> response = ApiResponse.<List<RecommendationResponse>>builder()
                    .code(500)
                    .message("Failed to fetch popular products: " + e.getMessage())
                    .result(null)
                    .build();

            return ResponseEntity.badRequest().body(response);
        }
    }
}

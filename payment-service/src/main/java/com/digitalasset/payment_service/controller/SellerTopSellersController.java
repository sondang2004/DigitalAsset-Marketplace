package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.TopSellerResponse;
import com.digitalasset.payment_service.service.SellerTopSellersService;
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
@RequestMapping("/api/v1/seller")
@RequiredArgsConstructor
public class SellerTopSellersController {
    private final SellerTopSellersService sellerTopSellersService;

    @GetMapping("/top-sellers")
    public ResponseEntity<ApiResponse<List<TopSellerResponse>>> getTopSellers(
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "earnings") String sortBy) {
        try {
            List<TopSellerResponse> topSellers;

            switch (sortBy.toLowerCase()) {
                case "sales":
                    topSellers = sellerTopSellersService.getTopSellersBySales(limit);
                    break;
                case "rating":
                    topSellers = sellerTopSellersService.getTopSellersByRating(limit);
                    break;
                case "orders":
                    topSellers = sellerTopSellersService.getTopSellersByOrders(limit);
                    break;
                default:
                    topSellers = sellerTopSellersService.getTopSellersByEarnings(limit);
            }

            ApiResponse<List<TopSellerResponse>> response = ApiResponse.<List<TopSellerResponse>>builder()
                    .code(200)
                    .message("Success")
                    .result(topSellers)
                    .build();

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting top sellers", e);

            ApiResponse<List<TopSellerResponse>> response = ApiResponse.<List<TopSellerResponse>>builder()
                    .code(500)
                    .message("Failed to fetch top sellers: " + e.getMessage())
                    .result(null)
                    .build();

            return ResponseEntity.badRequest().body(response);
        }
    }

    @GetMapping("/top-sellers/by-earnings")
    public ResponseEntity<ApiResponse<List<TopSellerResponse>>> getTopSellersByEarnings(
            @RequestParam(defaultValue = "10") int limit) {
        try {
            List<TopSellerResponse> topSellers = sellerTopSellersService.getTopSellersByEarnings(limit);

            ApiResponse<List<TopSellerResponse>> response = ApiResponse.<List<TopSellerResponse>>builder()
                    .code(200)
                    .message("Success")
                    .result(topSellers)
                    .build();

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting top sellers by earnings", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/top-sellers/by-sales")
    public ResponseEntity<ApiResponse<List<TopSellerResponse>>> getTopSellersBySales(
            @RequestParam(defaultValue = "10") int limit) {
        try {
            List<TopSellerResponse> topSellers = sellerTopSellersService.getTopSellersBySales(limit);

            ApiResponse<List<TopSellerResponse>> response = ApiResponse.<List<TopSellerResponse>>builder()
                    .code(200)
                    .message("Success")
                    .result(topSellers)
                    .build();

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting top sellers by sales", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/top-sellers/by-rating")
    public ResponseEntity<ApiResponse<List<TopSellerResponse>>> getTopSellersByRating(
            @RequestParam(defaultValue = "10") int limit) {
        try {
            List<TopSellerResponse> topSellers = sellerTopSellersService.getTopSellersByRating(limit);

            ApiResponse<List<TopSellerResponse>> response = ApiResponse.<List<TopSellerResponse>>builder()
                    .code(200)
                    .message("Success")
                    .result(topSellers)
                    .build();

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting top sellers by rating", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}

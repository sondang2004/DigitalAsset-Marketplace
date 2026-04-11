package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.OrderHistory;
import com.digitalasset.payment_service.service.OrderHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderHistoryController {

    private final OrderHistoryService orderHistoryService;

    @GetMapping("/history/{userId}")
    public ResponseEntity<ApiResponse<List<OrderHistory>>> getUserOrderHistory(
            @PathVariable String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int limit) {
        try {
            Page<OrderHistory> historyPage = orderHistoryService.getOrderHistory(userId, page, limit);
            List<OrderHistory> history = historyPage.getContent();

            ApiResponse<List<OrderHistory>> response = ApiResponse.<List<OrderHistory>>builder()
                    .code(200)
                    .message("Success")
                    .result(history)
                    .build();

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting order history", e);

            ApiResponse<List<OrderHistory>> response = ApiResponse.<List<OrderHistory>>builder()
                    .code(500)
                    .message("Failed to fetch order history: " + e.getMessage())
                    .result(null)
                    .build();

            return ResponseEntity.badRequest().body(response);
        }
    }
}
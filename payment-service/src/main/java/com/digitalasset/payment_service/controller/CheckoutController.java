package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.OrderResponse;
import com.digitalasset.payment_service.service.CheckoutService;
import com.digitalasset.payment_service.service.IdempotencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments/checkout")
@RequiredArgsConstructor
public class CheckoutController {

    private final CheckoutService checkoutService;
    private final IdempotencyService idempotencyService;

    @PostMapping
    public ApiResponse<OrderResponse> processCheckout(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = "X-Idempotency-Key", required = true) String idempotencyKey) {
        
        String userId = jwt.getSubject();
        String requestHash = idempotencyService.calculateHash(userId); // Use userId as simple payload for hash
        
        var record = idempotencyService.getRecord(idempotencyKey);
        if (record.isPresent()) {
            if (!record.get().getRequestHash().equals(requestHash)) {
                return ApiResponse.<OrderResponse>builder()
                        .code(400)
                        .message("Idempotency key used with different payload")
                        .build();
            }
            // Replay response
            try {
                OrderResponse cachedResponse = new com.fasterxml.jackson.databind.ObjectMapper()
                        .readValue(record.get().getResponseBody(), OrderResponse.class);
                return ApiResponse.<OrderResponse>builder()
                        .code(record.get().getResponseCode())
                        .message("Replayed from idempotency cache")
                        .result(cachedResponse)
                        .build();
            } catch (Exception e) {
                // Fallback if parsing fails
            }
        }

        OrderResponse response = checkoutService.processCheckout(userId);
        
        idempotencyService.saveRecord(idempotencyKey, requestHash, response, 200);
        
        return ApiResponse.<OrderResponse>builder()
                .code(200)
                .message("Checkout processed successfully")
                .result(response)
                .build();
    }
}

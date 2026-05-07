package com.digitalasset.payment_service.client.fallback;

import com.digitalasset.payment_service.client.CartServiceClient;
import com.digitalasset.payment_service.dto.external.CheckoutPayload;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
public class CartServiceFallback implements CartServiceClient {
    @Override
    public ApiResponse<CheckoutPayload> proceedToCheckout() {
        log.warn("Cart service is unavailable");
        return ApiResponse.<CheckoutPayload>builder()
                .code(503)
                .message("Cart service unavailable")
                .result(null)
                .build();
    }

    @Override
    public ApiResponse<Void> removeItem(String userId, UUID productId) {
        log.warn("Cart service is unavailable, cannot remove item {} for user {}", productId, userId);
        return ApiResponse.<Void>builder()
                .code(503)
                .message("Cart service unavailable")
                .result(null)
                .build();
    }

    @Override
    public ApiResponse<Void> internalRemoveItem(String userId, String internalApiKey, UUID productId) {
        log.warn("Cart service unavailable for internalRemoveItem, productId: {}", productId);
        return ApiResponse.<Void>builder().code(503).message("Cart service unavailable").build();
    }
}

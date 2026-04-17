package com.digitalasset.payment_service.client.fallback;

import com.digitalasset.payment_service.client.CartServiceClient;
import com.digitalasset.payment_service.dto.external.CheckoutPayload;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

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
}

package com.digitalasset.payment_service.client;

import com.digitalasset.payment_service.client.fallback.CartServiceFallback;
import com.digitalasset.payment_service.dto.external.CheckoutPayload;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(name = "cart-service", url = "${cart-service.url}", fallback = CartServiceFallback.class, configuration = com.digitalasset.payment_service.config.FeignAuthInterceptor.class)
public interface CartServiceClient {

    @PostMapping("/api/cart/checkout")
    ApiResponse<CheckoutPayload> proceedToCheckout();

    @DeleteMapping("/api/cart/items/{productId}")
    ApiResponse<Void> removeItem(@RequestHeader("X-User-Id") String userId, @PathVariable("productId") UUID productId);

    @DeleteMapping("/api/cart/internal/items/{productId}")
    ApiResponse<Void> internalRemoveItem(
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader("X-Internal-API-Key") String internalApiKey,
            @PathVariable("productId") UUID productId
    );
}

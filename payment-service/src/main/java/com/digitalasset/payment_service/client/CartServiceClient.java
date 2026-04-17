package com.digitalasset.payment_service.client;

import com.digitalasset.payment_service.client.fallback.CartServiceFallback;
import com.digitalasset.payment_service.dto.external.CheckoutPayload;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "cart-service", url = "${cart-service.url}", fallback = CartServiceFallback.class, configuration = com.digitalasset.payment_service.config.FeignAuthInterceptor.class)
public interface CartServiceClient {

    @PostMapping("/api/cart/checkout")
    ApiResponse<CheckoutPayload> proceedToCheckout();
}

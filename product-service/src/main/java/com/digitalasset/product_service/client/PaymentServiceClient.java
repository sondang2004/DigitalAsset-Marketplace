package com.digitalasset.product_service.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

@FeignClient(name = "payment-service", url = "${payment-service.url}")
public interface PaymentServiceClient {
    @GetMapping("/api/v1/orders/ownership")
    Boolean checkOwnership(
            @RequestParam UUID productId,
            @RequestParam String userId
    );
}

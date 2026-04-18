package com.digitalasset.download_service.client;

import com.digitalasset.download_service.dto.response.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

@FeignClient(name = "payment-service", url = "${services.payment.url}")
public interface PaymentServiceClient {
    @GetMapping("/api/v1/orders/ownership")
    ApiResponse<Boolean> checkOwnership(
            @RequestParam("productId") UUID productId,
            @RequestParam("userId") String userId,
            @RequestHeader("Authorization") String authorization
    );
}

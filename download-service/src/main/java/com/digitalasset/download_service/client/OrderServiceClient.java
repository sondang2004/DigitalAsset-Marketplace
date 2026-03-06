package com.digitalasset.download_service.client;

import com.digitalasset.download_service.dto.response.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.UUID;

@FeignClient(name = "order-service", url = "${services.order.url}")
public interface OrderServiceClient {

    @GetMapping("/user/{userId}/owns/{productId}")
    ApiResponse<Boolean> checkOwnership(@PathVariable("userId") UUID userId, @PathVariable("productId") UUID productId);

    @GetMapping("/{productId}/license/{userId}")
    ApiResponse<String> getLicenseKey(@PathVariable("productId") UUID productId, @PathVariable("userId") UUID userId);
}

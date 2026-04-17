package com.digitalasset.product_service.client;

import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.OrderHistoryDto;
import com.digitalasset.product_service.dto.response.TopProductResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

@FeignClient(name = "payment-service", url = "${payment-service.url}")
public interface PaymentServiceClient {
    @GetMapping("/api/v1/orders/ownership")
    Boolean checkOwnership(
            @RequestParam UUID productId,
            @RequestParam String userId
    );

    @GetMapping("/api/v1/orders/history/{userId}")
    ApiResponse<List<OrderHistoryDto>> getUserOrderHistory(
            @PathVariable("userId") String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int limit
    );

    @GetMapping("/api/v1/public/products/top-selling")
    ApiResponse<List<TopProductResponse>> getTopSellingProducts(@RequestParam(defaultValue = "10") int limit);
}

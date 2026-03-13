package com.digitalasset.payment_service.client;

import com.digitalasset.payment_service.dto.external.ProductResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "product-service", url = "${product-service.url}")
public interface ProductServiceClient {

    @GetMapping("/api/v1/public/products/{id}")
    ApiResponse<ProductResponse> getProduct(@PathVariable("id") UUID id);
}

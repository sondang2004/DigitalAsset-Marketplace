package com.digitalasset.cart_service.client;

import com.digitalasset.cart_service.dto.response.ApiResponse;
import com.digitalasset.cart_service.dto.response.OwnershipResponse;
import com.digitalasset.cart_service.dto.response.PlatformSettingsResponse;
import com.digitalasset.cart_service.dto.response.ProductResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

@FeignClient(name = "product-service", url = "${product-service.url}", configuration = FeignConfig.class)
public interface ProductServiceClient {

    @GetMapping("/api/v1/public/products/{id}")
    ApiResponse<ProductResponse> getProduct(@PathVariable("id") UUID productId);


    @GetMapping("/api/v1/public/products/{id}/ownership")
    OwnershipResponse checkOwnership(@PathVariable("id") UUID productId);

    @GetMapping("/api/v1/internal/settings")
    PlatformSettingsResponse getPlatformSettings();
}

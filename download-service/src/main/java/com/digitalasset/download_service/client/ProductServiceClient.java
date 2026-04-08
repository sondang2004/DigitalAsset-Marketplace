package com.digitalasset.download_service.client;

import com.digitalasset.download_service.dto.response.InternalProductStorageDto;
import com.digitalasset.download_service.dto.response.LicenseValidationResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

@FeignClient(name = "product-service", url = "${services.product.url:http://localhost:8081}")
public interface ProductServiceClient {

    @GetMapping("/api/v1/internal/products/{productId}/storage")
    InternalProductStorageDto getProductStorageMetadata(@PathVariable("productId") UUID productId);

    @GetMapping("/api/v1/internal/licenses/validate")
    LicenseValidationResponse validateLicense(@RequestParam("buyerId") UUID buyerId, @RequestParam("productId") UUID productId);
}

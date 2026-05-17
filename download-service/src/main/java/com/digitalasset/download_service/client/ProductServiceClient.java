package com.digitalasset.download_service.client;

import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.dto.response.InternalProductStorageDto;
import com.digitalasset.download_service.dto.response.ProductMetadataResponse;
import com.digitalasset.download_service.dto.response.ProductResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.UUID;

@FeignClient(name = "product-service", url = "${services.product.url}")
public interface ProductServiceClient {

    @GetMapping("/api/v1/internal/products/{productId}/storage")
    InternalProductStorageDto getProductStorageMetadata(@PathVariable("productId") UUID productId);

    @GetMapping("/api/v1/public/products/{id}")
    ApiResponse<ProductResponse> getProduct(@PathVariable("id") UUID id);

    @GetMapping("/api/v1/internal/files/{fileUuid}/info")
    InternalProductStorageDto getFileInfo(@PathVariable("fileUuid") UUID fileUuid);
}

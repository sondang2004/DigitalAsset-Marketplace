package com.digitalasset.payment_service.client.fallback;

import com.digitalasset.payment_service.client.ProductServiceClient;
import com.digitalasset.payment_service.dto.external.ProductResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.OwnershipResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
public class ProductServiceFallback implements ProductServiceClient {

    @Override
    public ApiResponse<ProductResponse> getProduct(UUID id) {
        log.warn("Product service is unavailable, returning fallback response for product: {}", id);
        return ApiResponse.<ProductResponse>builder()
                .code(503)
                .message("Product service unavailable")
                .result(null)
                .build();
    }

    @Override
    public OwnershipResponse checkProductOwnership(UUID productId) {
        log.warn("Product service is unavailable for ownership check, returning false for product: {}", productId);
        OwnershipResponse response = new OwnershipResponse();
        response.setOwned(false);
        return response;
    }
}

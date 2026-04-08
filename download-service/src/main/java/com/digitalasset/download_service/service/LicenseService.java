package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.dto.response.LicenseValidationResponse;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Service
public class LicenseService {

    private final ProductServiceClient productServiceClient;

    public LicenseService(ProductServiceClient productServiceClient) {
        this.productServiceClient = productServiceClient;
    }

    /**
     * Evaluates ownership and limits through Product Service.
     */
    public Mono<LicenseValidationResponse> validateLicense(UUID userId, UUID productId) {
        return Mono.fromCallable(() -> productServiceClient.validateLicense(userId, productId))
                .onErrorMap(e -> new RuntimeException("License verification failed: " + e.getMessage()));
    }
}

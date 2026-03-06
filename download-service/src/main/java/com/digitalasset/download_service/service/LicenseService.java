package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.OrderServiceClient;
import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.repository.RevokedLicenseRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Service
public class LicenseService {

    private final OrderServiceClient orderServiceClient;
    private final RevokedLicenseRepository revokedLicenseRepository;

    public LicenseService(OrderServiceClient orderServiceClient, RevokedLicenseRepository revokedLicenseRepository) {
        this.orderServiceClient = orderServiceClient;
        this.revokedLicenseRepository = revokedLicenseRepository;
    }

    /**
     * Evaluates ownership through external Order Service.
     */
    public Mono<Boolean> verifyOwnership(UUID userId, UUID productId) {
        return Mono.fromCallable(() -> orderServiceClient.checkOwnership(userId, productId))
                .map(ApiResponse::getResult)
                .onErrorReturn(false);
    }

    /**
     * Checks if the specific license ID has been formally revoked in the local
     * database.
     */
    public Mono<Boolean> isLicenseRevoked(UUID licenseId) {
        return revokedLicenseRepository.existsById(licenseId);
    }

    /**
     * Fetches the raw license string from external Order Service.
     */
    public Mono<String> getLicenseKey(UUID userId, UUID productId) {
        return Mono.fromCallable(() -> orderServiceClient.getLicenseKey(productId, userId))
                .filter(ApiResponse::isSuccess) // Make sure to implement isSuccess if not there, or check code
                .map(ApiResponse::getResult)
                .switchIfEmpty(Mono.error(new RuntimeException("License not found or access denied")));
    }
}

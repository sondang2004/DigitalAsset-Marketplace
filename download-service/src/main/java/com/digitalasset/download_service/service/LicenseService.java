package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.entity.DownloadLimit;
import com.digitalasset.download_service.repository.DownloadLimitRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class LicenseService {

    private final PaymentServiceClient paymentServiceClient;
    private final DownloadLimitRepository downloadLimitRepository;

    private static final int MAX_DOWNLOADS_PER_LICENSE = 5;

    /**
     * Kiểm tra ownership và download limits
     * @return Mono<Boolean> true nếu hợp lệ, false nếu không
     */
    public Mono<Boolean> validateLicense(UUID userId, UUID productId, String token) {
        log.info("Validating license for user: {}, product: {}", userId, productId);

        return checkOwnership(userId, productId, token)
                .flatMap(owned -> {
                    if (!owned) {
                        log.warn("User {} does not own product {}", userId, productId);
                        return Mono.just(false);
                    }
                    return checkDownloadLimit(userId, productId);
                });
    }

    /**
     * Kiểm tra ownership qua payment-service
     */
    private Mono<Boolean> checkOwnership(UUID userId, UUID productId, String token) {
        return Mono.fromCallable(() -> {
            ApiResponse<Boolean> response = paymentServiceClient.checkOwnership(productId, userId.toString(), "Bearer " + token);
            boolean owned = response != null && response.isSuccess() && Boolean.TRUE.equals(response.getResult());
            log.debug("Ownership check for user {} product {}: {}", userId, productId, owned);
            return owned;
        }).onErrorReturn(false);
    }

    /**
     * Kiểm tra và cập nhật download limit
     */
    private Mono<Boolean> checkDownloadLimit(UUID userId, UUID productId) {
        return downloadLimitRepository.findByUserIdAndProductId(userId, productId)
                .defaultIfEmpty(DownloadLimit.builder()
                        .userId(userId)
                        .productId(productId)
                        .downloadCount(0)
                        .build())
                .flatMap(limit -> {
                    if (limit.getDownloadCount() >= MAX_DOWNLOADS_PER_LICENSE) {
                        log.warn("User {} exceeded download limit ({}/{}) for product {}",
                                userId, limit.getDownloadCount(), MAX_DOWNLOADS_PER_LICENSE, productId);
                        return Mono.just(false);
                    }

                    log.info("User {} download {}/{} for product {}",
                            userId, limit.getDownloadCount() + 1, MAX_DOWNLOADS_PER_LICENSE, productId);

                    limit.setDownloadCount(limit.getDownloadCount() + 1);
                    limit.setLastDownloadTime(LocalDateTime.now());
                    return downloadLimitRepository.save(limit)
                            .thenReturn(true);
                });
    }
}
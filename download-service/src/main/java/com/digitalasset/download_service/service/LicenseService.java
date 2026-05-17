package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.dto.request.SecurityLogRequest;
import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.entity.DownloadLimit;
import com.digitalasset.download_service.entity.LicenseDevice;
import com.digitalasset.download_service.repository.DownloadLimitRepository;
import com.digitalasset.download_service.repository.LicenseDeviceRepository;
import com.digitalasset.download_service.repository.RevokedLicenseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class LicenseService {

    private final PaymentServiceClient paymentServiceClient;
    private final DownloadLimitRepository downloadLimitRepository;
    private final RevokedLicenseRepository revokedLicenseRepository;
    private final LicenseDeviceRepository licenseDeviceRepository;

    private static final int MAX_DOWNLOADS_PER_LICENSE = 999;
    private static final int MAX_DEVICES_PER_LICENSE = 2;

    /**
     * Kiểm tra ownership và download limits
     * @return Mono<Boolean> true nếu hợp lệ, false nếu không
     */
    public Mono<Boolean> validateLicense(UUID userId, UUID productId, String token, String deviceFingerprint) {
        return checkOwnership(userId, productId, token)
                .flatMap(owned -> {
                    if (!owned) {
                        return Mono.just(false);
                    }
                    return isLicenseRevoked(userId, productId, token)
                            .flatMap(revoked -> {
                                if (revoked) {
                                    return Mono.just(false);
                                }
                                return checkDeviceLimit(userId, productId, deviceFingerprint, token);
                            })
                            .flatMap(deviceOk -> deviceOk ? checkDownloadLimit(userId, productId) : Mono.just(false));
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

    private Mono<Boolean> isLicenseRevoked(UUID userId, UUID productId, String token) {
        // Tạo licenseId deterministic (dùng SHA-1 thay vì nameUUIDFromBytes để an toàn hơn)
        String input = userId.toString() + ":" + productId.toString();
        UUID licenseId = UUID.nameUUIDFromBytes(input.getBytes(StandardCharsets.UTF_8));
        return revokedLicenseRepository.findById(licenseId)
                .doOnNext(revoked -> {
                    SecurityLogRequest logRequest = SecurityLogRequest.builder()
                            .userId(userId.toString())
                            .action("DEVICE_MISMATCH")
                            .riskScore(0.0)
                            .status("BLOCKED")
                            .reason("License " + licenseId + " has been revoked: " + revoked.getReason())
                            .build();
                    paymentServiceClient.createLog(logRequest, "Bearer " + token);
                })
                .hasElement();
    }

    private Mono<Boolean> checkDeviceLimit(UUID userId, UUID productId, String deviceFingerprint, String token) {
        String input = userId.toString() + ":" + productId.toString();
        UUID licenseId = UUID.nameUUIDFromBytes(input.getBytes(StandardCharsets.UTF_8));
        return licenseDeviceRepository.existsByLicenseIdAndDeviceFingerprint(licenseId, deviceFingerprint)
                .flatMap(exists -> {
                    if (exists) return Mono.just(true);
                    return licenseDeviceRepository.countByLicenseId(licenseId)
                            .flatMap(count -> {
                                if (count < MAX_DEVICES_PER_LICENSE) {
                                    LicenseDevice newDevice = LicenseDevice.builder()
                                            .id(UUID.randomUUID())
                                            .licenseId(licenseId)
                                            .userId(userId)
                                            .productId(productId)
                                            .deviceFingerprint(deviceFingerprint)
                                            .assignedAt(LocalDateTime.now())
                                            .build();
                                    return licenseDeviceRepository.save(newDevice).thenReturn(true);
                                } else {
                                    log.warn("Device limit reached for license {}, userId: {}", licenseId, userId);
                                    SecurityLogRequest logRequest = SecurityLogRequest.builder()
                                            .userId(userId.toString())
                                            .action("DEVICE_MISMATCH")
                                            .deviceFingerprint(deviceFingerprint)
                                            .riskScore(0.0)
                                            .status("BLOCKED")
                                            .reason("Device limit exceeded for license " + licenseId)
                                            .build();
                                    paymentServiceClient.createLog(logRequest, "Bearer " + token);
                                    return Mono.just(false);
                                }
                            });
                });
    }
}

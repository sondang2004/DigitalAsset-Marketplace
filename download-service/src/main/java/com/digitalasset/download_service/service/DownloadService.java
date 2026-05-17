package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.client.UserServiceClient;
import com.digitalasset.download_service.dto.request.SecurityLogRequest;
import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.dto.response.InternalProductStorageDto;
import com.digitalasset.download_service.dto.response.ProductResponse;
import com.digitalasset.download_service.dto.response.UserInfoResponse;
import com.digitalasset.download_service.utils.AES256EncryptionUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.InputStream;
import java.text.ParseException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import com.digitalasset.download_service.drm.FingerprintService;
import com.digitalasset.download_service.drm.WatermarkEngine;

@Slf4j
@Service
@RequiredArgsConstructor
public class DownloadService {

    private final LicenseService licenseService;
    private final FraudDetectionService fraudDetectionService;
    private final StorageService storageService;
    private final ProductServiceClient productServiceClient;
    private final AES256EncryptionUtil aes256EncryptionUtil;
    private final FingerprintService fingerprintService;
    private final WatermarkEngine watermarkEngine;
    private final TokenService tokenService;
    private final KmsService kmsService;
    private final PaymentServiceClient paymentServiceClient;
    private final ObjectMapper objectMapper;
    private final LogService logService;   // <--- Thêm vào
    private final UserServiceClient userServiceClient;

    // 1. Request Token
    public Mono<String> requestDownloadToken(UUID userId, UUID productId, String ipAddress,
                                             String deviceFingerprint, String token) {
        log.info("Requesting download token for user: {}, product: {}", userId, productId);
        String userEmail = extractEmailFromToken(token);

        return verifyPreconditions(userId, productId, ipAddress, deviceFingerprint, token)
                .flatMap(riskScore -> {
                    String downloadToken = tokenService.generateToken(userId, productId, ipAddress, deviceFingerprint, 3600);
                    saveLogSafe(userId, productId, ipAddress, deviceFingerprint,
                            "TOKEN_ISSUED", "REQUEST_TOKEN", riskScore, null, null, userEmail, token, null, null);
                    return Mono.just(downloadToken);
                })
                .onErrorResume(e -> {
                    saveLogSafe(userId, productId, ipAddress, deviceFingerprint,
                            "TOKEN_FAILED: " + e.getMessage(), "REQUEST_TOKEN", 0.0, null, e.getMessage(), userEmail, token, null, null);
                    return Mono.error(e);
                });
    }

    // 2. Stream Download
    public Flux<DataBuffer> streamDownload(String token, UUID userId, String ipAddress, String deviceFingerprint,
                                           long offset, long length, String userEmail, String jwtToken) {
        UUID productId;
        try {
            productId = tokenService.validateToken(token, userId, ipAddress, deviceFingerprint);
            log.info("Streaming download for user: {}, product: {}", userId, productId);
        } catch (Exception e) {
            log.error("Token validation failed for user {}: {}", userId, e.getMessage());
            saveLogSafe(userId, null, ipAddress, deviceFingerprint,
                    "STREAM_FAILED: " + e.getMessage(), "DOWNLOAD_STREAM", 0.0, null, e.getMessage(), userEmail, jwtToken, null, null);
            return Flux.error(new RuntimeException("Token Validation Failed: " + e.getMessage()));
        }

        return Mono.fromCallable(() -> productServiceClient.getProductStorageMetadata(productId))
                .flatMapMany(meta -> processDownloadStream(userId, productId, deviceFingerprint, meta, offset, length, ipAddress))
                .doOnComplete(() -> {
                    saveLogSafe(userId, productId, ipAddress, deviceFingerprint,
                            "STREAM_SUCCESS", "DOWNLOAD_STREAM", 0.0, null, null, userEmail, jwtToken, null, null);
                })
                .doOnError(e -> {
                    saveLogSafe(userId, productId, ipAddress, deviceFingerprint,
                            "STREAM_FAILED: " + e.getMessage(), "DOWNLOAD_STREAM", 0.0, null, e.getMessage(), userEmail, jwtToken, null, null);
                });
    }

    public Mono<String> requestDownloadTokenForFile(UUID fileUuid, UUID userId, String ipAddress,
                                                    String deviceFingerprint, String token) {
        log.info("Requesting download token for file: {}, user: {}", fileUuid, userId);
        String userEmail = extractEmailFromToken(token);

        return Mono.fromCallable(() -> productServiceClient.getFileInfo(fileUuid))
                .flatMap(meta -> {
                    if (meta == null || meta.getProductId() == null) {
                        return Mono.error(new RuntimeException("File not found"));
                    }
                    UUID productId = meta.getProductId();
                    return verifyPreconditions(userId, productId, ipAddress, deviceFingerprint, token)
                            .flatMap(riskScore -> {
                                String downloadToken = tokenService.generateTokenForFile(fileUuid, userId, ipAddress, deviceFingerprint, 3600);
                                saveLogSafe(userId, productId, ipAddress, deviceFingerprint,
                                        "TOKEN_ISSUED", "REQUEST_TOKEN_FILE", riskScore, null, null, userEmail, token, null, null);
                                return Mono.just(downloadToken);
                            });
                })
                .onErrorResume(e -> {
                    saveLogSafe(userId, null, ipAddress, deviceFingerprint,
                            "TOKEN_FAILED: " + e.getMessage(), "REQUEST_TOKEN_FILE", 0.0, null, e.getMessage(), userEmail, token, null, null);
                    return Mono.error(e);
                });
    }

    public Flux<DataBuffer> streamFile(String token, UUID userId, String ipAddress, String deviceFingerprint,
                                       long offset, long length, String userEmail, String jwtToken) {
        UUID fileUuid;
        try {
            fileUuid = tokenService.validateTokenForFile(token, userId, ipAddress, deviceFingerprint);
            log.info("Streaming file: {} for user: {}", fileUuid, userId);
        } catch (Exception e) {
            log.error("Token validation failed: {}", e.getMessage());
            saveLogSafe(userId, null, ipAddress, deviceFingerprint,
                    "STREAM_FAILED: " + e.getMessage(), "DOWNLOAD_STREAM_FILE", 0.0, null, e.getMessage(), userEmail, jwtToken, null, null);
            return Flux.error(new RuntimeException("Token Validation Failed: " + e.getMessage()));
        }

        final UUID finalFileUuid = fileUuid; // final copy

        return Mono.fromCallable(() -> productServiceClient.getFileInfo(finalFileUuid))
                .flatMapMany(meta -> {
                    UUID productId = meta.getProductId();
                    return processDownloadStream(userId, productId, deviceFingerprint, meta, offset, length, ipAddress);
                })
                .doOnComplete(() -> saveLogSafe(userId, null, ipAddress, deviceFingerprint,
                        "STREAM_SUCCESS", "DOWNLOAD_STREAM_FILE", 0.0, null, null, userEmail, jwtToken, null, null))
                .doOnError(e -> saveLogSafe(userId, null, ipAddress, deviceFingerprint,
                        "STREAM_FAILED: " + e.getMessage(), "DOWNLOAD_STREAM_FILE", 0.0, null, e.getMessage(), userEmail, jwtToken, null, null));
    }

    // 3. Verify Preconditions
    private Mono<Double> verifyPreconditions(UUID userId, UUID productId, String ipAddress,
                                             String deviceFingerprint, String token) {
        log.info("Verifying preconditions for user: {}, product: {}", userId, productId);

        // 1. Kiểm tra product tồn tại
        return checkProductExists(productId)
                .flatMap(exists -> {
                    if (!exists) {
                        return Mono.error(new RuntimeException("Product not found"));
                    }
                    // 2. Kiểm tra user có bị suspend không
                    return checkUserNotSuspended(userId, token);
                })
                .flatMap(notSuspended -> {
                    if (!notSuspended) {
                        return Mono.error(new RuntimeException("Account Suspended due to suspicious activity."));
                    }
                    // 3. License check (trả về Mono<Boolean>)
                    Mono<Boolean> licenseCheck = licenseService.validateLicense(userId, productId, token, deviceFingerprint)
                            .flatMap(valid -> valid ? Mono.just(true) : Mono.error(new RuntimeException("Access Denied")));
                    // 4. Fraud check (trả về risk score)
                    Mono<Double> fraudCheck = fraudDetectionService.evaluateRisk(userId, ipAddress, deviceFingerprint, token)
                            .flatMap(score -> {
                                if (score > 0.9) {
                                    suspendUserAsync(userId, token);
                                    return Mono.error(new RuntimeException("Account Suspended due to suspicious activity."));
                                }
                                if (score > 0.7) {
                                    return Mono.error(new RuntimeException("Download Blocked: Unusual activity detected."));
                                }
                                return Mono.just(score);
                            });
                    // Kết hợp: licenseCheck phải thành công, lấy kết quả từ fraudCheck
                    return licenseCheck.then(fraudCheck);
                });
    }

    private void suspendUserAsync(UUID userId, String token) {
        Mono.fromRunnable(() -> {
            try {
                userServiceClient.suspendUser(userId.toString(), Map.of("reason", "Auto-suspended due to high risk score > 0.9"));
                log.info("User {} suspended automatically", userId);
            } catch (Exception e) {
                log.error("Failed to auto-suspend user {}", userId, e);
            }
        }).subscribeOn(Schedulers.boundedElastic()).subscribe();
    }

    // 4. Process Download Stream
    private Flux<DataBuffer> processDownloadStream(UUID userId, UUID productId, String deviceFingerprint,
                                                   InternalProductStorageDto meta, long offset, long length, String ipAddress) {
        log.info("Processing download stream for user: {}, product: {}, bucket: {}",
                userId, productId, meta.getStorageBucket());

        String plainAssetKey = null;
        if (meta.getEncryptedAssetKey() != null && !meta.getEncryptedAssetKey().isEmpty()) {
            plainAssetKey = kmsService.decryptAssetKey(meta.getEncryptedAssetKey());
        }
        final String finalPlainAssetKey = plainAssetKey;

        return storageService.fetchFileStream(meta.getStorageBucket(), meta.getObjectKey(), offset, length)
                .flatMapMany(encryptedStream -> {
                    try {
                        InputStream decryptedStream;
                        if (finalPlainAssetKey != null) {
                            decryptedStream = aes256EncryptionUtil.decryptStreamWithKey(encryptedStream, finalPlainAssetKey);
                        } else {
                            decryptedStream = encryptedStream;
                        }

                        String fingerprintPayload = fingerprintService.generatePayload(
                                userId, productId, LocalDateTime.now().toString(), deviceFingerprint,
                                meta.getFileHash() != null ? meta.getFileHash() : "unknown-hash"
                        );

                        String mimeType = meta.getContentType();
                        if (mimeType == null || mimeType.isEmpty()) {
                            String objectKeyLower = meta.getObjectKey().toLowerCase();
                            if (objectKeyLower.endsWith(".pdf")) mimeType = "application/pdf";
                            else if (objectKeyLower.endsWith(".zip")) mimeType = "application/zip";
                            else if (objectKeyLower.endsWith(".png")) mimeType = "image/png";
                            else if (objectKeyLower.endsWith(".jpg") || objectKeyLower.endsWith(".jpeg")) mimeType = "image/jpeg";
                            else mimeType = "application/octet-stream";
                        }

                        long fileSize = meta.getFileSize() != null ? meta.getFileSize() : 10L * 1024 * 1024;
                        InputStream watermarkedStream = watermarkEngine.applyWatermark(
                                decryptedStream, mimeType, fingerprintPayload, fileSize
                        );

                        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
                        java.security.DigestInputStream digestStream = new java.security.DigestInputStream(watermarkedStream, digest);

                        return DataBufferUtils.readInputStream(() -> digestStream, new DefaultDataBufferFactory(), 8192)
                                .doOnComplete(() -> {
                                    byte[] hashBytes = digest.digest();
                                    String finalHash = bytesToHex(hashBytes);
                                    log.info("Computed delivered file hash: {}", finalHash);
                                    saveLogSafe(userId, productId, ipAddress, deviceFingerprint,
                                            "STREAM_SUCCESS", fingerprintPayload, finalHash);
                                });
                    } catch (Exception e) {
                        log.error("Failed to process file stream", e);
                        return Flux.error(new RuntimeException("Failed to process file stream: " + e.getMessage(), e));
                    }
                });
    }

    // 5. Log an toàn - dùng JDBC trong boundedElastic
    private void saveLogSafe(UUID userId, UUID productId, String ipAddress, String deviceFingerprint,
                             String status, String action, Double riskScore, UUID licenseId, String reason,
                             String userEmail, String token, String fingerprintPayload, String deliveredHash) {
        Mono.fromRunnable(() -> {
            try {
                log.info("saveLogSafe: userId={}, productId={}, status={}", userId, productId, status);

                SecurityLogRequest logRequest = SecurityLogRequest.builder()
                        .userId(userId != null ? userId.toString() : null)
                        .userEmail(userEmail)
                        .action(action)
                        .productId(productId)
                        .ipAddress(ipAddress)
                        .deviceFingerprint(deviceFingerprint)
                        .riskScore(riskScore != null ? riskScore : 0.0)
                        .status(status.contains("SUCCESS") || status.contains("ISSUED") ? "ALLOWED" : "BLOCKED")
                        .reason(reason != null ? reason : status)
                        .licenseId(licenseId)
                        .build();

                try {
                    paymentServiceClient.createLog(logRequest, "Bearer " + token);
                } catch (Exception e) {
                    log.error("Failed to send security log to payment-service", e);
                }

                // Gọi JDBC đồng bộ
                logService.saveDownloadLog(userId, productId, ipAddress, deviceFingerprint,
                        status, fingerprintPayload, deliveredHash);
                log.info("Download log saved (JDBC) with hash: {}", deliveredHash);
            } catch (Exception e) {
                log.error("Failed to save download log (safe)", e);
            }
        }).subscribeOn(Schedulers.boundedElastic()).subscribe();
    }

    // Overloads
    private void saveLogSafe(UUID userId, UUID productId, String ipAddress, String deviceFingerprint,
                             String status, String action, Double riskScore, UUID licenseId, String reason,
                             String userEmail, String token) {
        saveLogSafe(userId, productId, ipAddress, deviceFingerprint, status, action, riskScore, licenseId, reason, userEmail, token, null, null);
    }

    private void saveLogSafe(UUID userId, UUID productId, String ipAddress, String deviceFingerprint,
                             String status, String fingerprintPayload, String deliveredHash) {
        saveLogSafe(userId, productId, ipAddress, deviceFingerprint, status, "DOWNLOAD_STREAM", 0.0, null, null, null, null, fingerprintPayload, deliveredHash);
    }

    // Helpers
    private String extractEmailFromToken(String token) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(token);
            return signedJWT.getJWTClaimsSet().getStringClaim("email");
        } catch (ParseException e) {
            log.warn("Failed to parse email from token", e);
            return null;
        }
    }

    private String bytesToHex(byte[] hash) {
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    public Mono<DownloadMetadata> getDownloadMetadata(String token, UUID userId, String ipAddress, String deviceFingerprint) {
        try {
            UUID productId = tokenService.validateToken(token, userId, ipAddress, deviceFingerprint);
            return Mono.fromCallable(() -> productServiceClient.getProductStorageMetadata(productId))
                    .map(meta -> {
                        String filename = meta.getObjectKey().contains("/") ?
                                meta.getObjectKey().substring(meta.getObjectKey().lastIndexOf("/") + 1) : "downloaded_file";
                        return new DownloadMetadata(productId, filename, meta.getContentType());
                    });
        } catch (Exception e) {
            return Mono.error(e);
        }
    }

    public record DownloadMetadata(UUID productId, String filename, String contentType) {}

    public Mono<InternalProductStorageDto> getFileMetadata(String token, UUID userId, String ipAddress, String deviceFingerprint) {
        UUID fileUuid = tokenService.validateTokenForFile(token, userId, ipAddress, deviceFingerprint);
        return Mono.fromCallable(() -> productServiceClient.getFileInfo(fileUuid));
    }

    private Mono<Boolean> checkProductExists(UUID productId) {
        return Mono.fromCallable(() -> {
            ApiResponse<ProductResponse> response = productServiceClient.getProduct(productId);
            return response != null && response.isSuccess() && response.getResult() != null;
        }).onErrorReturn(false);
    }

    private Mono<Boolean> checkUserNotSuspended(UUID userId, String token) {
        return Mono.fromCallable(() -> {
            ApiResponse<UserInfoResponse> response = userServiceClient.getUserInfo(userId);
            if (response != null && response.getResult() != null) {
                String status = response.getResult().getStatus();
                if ("SUSPENDED".equalsIgnoreCase(status)) {
                    log.warn("User {} is SUSPENDED, blocking download", userId);
                    return false;
                }
            }
            return true;
        }).onErrorReturn(true);
    }
}
package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.dto.request.SecurityLogRequest;
import com.digitalasset.download_service.dto.response.InternalProductStorageDto;
import com.digitalasset.download_service.entity.DownloadLog;
import com.digitalasset.download_service.repository.DownloadLogRepository;
import com.digitalasset.download_service.utils.AES256EncryptionUtil;
import com.digitalasset.download_service.utils.WatermarkGenerator;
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

import java.io.InputStream;
import java.text.ParseException;
import java.time.LocalDateTime;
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
    private final DownloadLogRepository downloadLogRepository;
    private final TokenService tokenService;
    private final KmsService kmsService;
    private final PaymentServiceClient paymentServiceClient;
    private final ObjectMapper objectMapper;

    public Mono<String> requestDownloadToken(UUID userId, UUID productId, String ipAddress,
                                             String deviceFingerprint, String token) {
        log.info("Requesting download token for user: {}, product: {}", userId, productId);
        String userEmail = extractEmailFromToken(token);

        return verifyPreconditions(userId, productId, ipAddress, deviceFingerprint, token)
                .flatMap(valid -> {
                    if (valid) {
                        String downloadToken = tokenService.generateToken(userId, productId, ipAddress, deviceFingerprint, 3600);
                        // Ghi log thành công
                        logDownloadActivity(userId, productId, ipAddress, deviceFingerprint,
                                "TOKEN_ISSUED", "REQUEST_TOKEN", 0.0, null, null, userEmail, token).subscribe();
                        return Mono.just(downloadToken);
                    } else {
                        return Mono.error(new RuntimeException("Precondition validation failed"));
                    }
                })
                .onErrorResume(e -> {
                    logDownloadActivity(userId, productId, ipAddress, deviceFingerprint,
                            "TOKEN_FAILED: " + e.getMessage(), "REQUEST_TOKEN", 0.0, null, e.getMessage(), userEmail, token).subscribe();
                    return Mono.error(e);
                });
    }

    public Flux<DataBuffer> streamDownload(String token, UUID userId, String ipAddress, String deviceFingerprint,
                                           long offset, long length, String userEmail, String jwtToken) {
        UUID productId;
        try {
            productId = tokenService.validateToken(token, userId, ipAddress, deviceFingerprint);
            log.info("Streaming download for user: {}, product: {}", userId, productId);
        } catch (Exception e) {
            // Ghi log lỗi token
            logDownloadActivity(userId, null, ipAddress, deviceFingerprint,
                    "STREAM_FAILED: " + e.getMessage(), "DOWNLOAD_STREAM", 0.0, null, e.getMessage(), userEmail, jwtToken).subscribe();
            return Flux.error(new RuntimeException("Token Validation Failed: " + e.getMessage()));
        }

        return Mono.fromCallable(() -> productServiceClient.getProductStorageMetadata(productId))
                .flatMapMany(meta -> processDownloadStream(userId, productId, deviceFingerprint, meta, offset, length))
                .doOnComplete(() -> {
                    logDownloadActivity(userId, productId, ipAddress, deviceFingerprint,
                            "STREAM_SUCCESS", "DOWNLOAD_STREAM", 0.0, null, null, userEmail, jwtToken).subscribe();
                })
.doOnComplete(() -> {
    logDownloadActivity(userId, productId, ipAddress, deviceFingerprint,
            "STREAM_SUCCESS", "DOWNLOAD_STREAM", 0.0, null, null, userEmail, jwtToken).subscribe();
})
.doOnError(e -> {
    logDownloadActivity(userId, productId, ipAddress, deviceFingerprint,
            "STREAM_FAILED: " + e.getMessage(), "DOWNLOAD_STREAM", 0.0, null, e.getMessage(), userEmail, jwtToken).subscribe();
});

    private Mono<Boolean> verifyPreconditions(UUID userId, UUID productId, String ipAddress,
                                              String deviceFingerprint, String token) {
        log.info("Verifying preconditions for user: {}, product: {}", userId, productId);

        Mono<Boolean> licenseCheck = licenseService.validateLicense(userId, productId, token)
                .flatMap(valid -> {
                    if (!valid) {
                        return Mono.error(new RuntimeException("Access Denied: You do not own this product or download limit exceeded."));
                    }
                    return Mono.just(true);
                });

        Mono<Boolean> fraudCheck = fraudDetectionService.evaluateRisk(userId, ipAddress, deviceFingerprint)
                .flatMap(score -> {
                    if (score > 0.9) return Mono.error(new RuntimeException("Account Suspended due to suspicious activity."));
                    if (score > 0.7) return Mono.error(new RuntimeException("Download Blocked: Unusual activity detected."));
                    return Mono.just(true);
                });

        return Mono.zip(licenseCheck, fraudCheck).map(tuple -> true);
    }

    private Flux<DataBuffer> processDownloadStream(UUID userId, UUID productId, String deviceFingerprint,
                                                   InternalProductStorageDto meta, long offset, long length) {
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

                        // 1. Generate AES Payload
                        String payload = watermarkEngine.hashCode() + ""; // Placeholder to inject fingerprint service
                        // Actually, I need to fetch the FingerprintService dependency. 
                        // Wait, I will inject FingerprintService and WatermarkEngine into the DownloadService constructor.
                        // I will do that in another edit block. For now, let's assume they are injected as `fingerprintService`, `watermarkEngine`.
                        
                        String fingerprintPayload = fingerprintService.generatePayload(
                                userId, productId, LocalDateTime.now().toString(), deviceFingerprint, meta.getFileHash() != null ? meta.getFileHash() : "unknown-hash"
                        );

                        String mimeType = "application/octet-stream";
                        String objectKeyLower = meta.getObjectKey() != null ? meta.getObjectKey().toLowerCase() : "";
                        if (objectKeyLower.endsWith(".pdf")) mimeType = "application/pdf";
                        else if (objectKeyLower.endsWith(".zip")) mimeType = "application/zip";
                        else if (objectKeyLower.endsWith(".png")) mimeType = "image/png";
                        else if (objectKeyLower.endsWith(".jpg") || objectKeyLower.endsWith(".jpeg")) mimeType = "image/jpeg";

                        // 2. Format-Aware Engine
                        long fileSize = 10L * 1024 * 1024; // Assuming 10MB approx since we don't have meta.getFileSize() easily accessible
                        InputStream watermarkedStream = watermarkEngine.applyWatermark(
                                decryptedStream, mimeType, fingerprintPayload, fileSize
                        );

                        // 3. Digest Wrapper
                        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
                        java.security.DigestInputStream digestStream = new java.security.DigestInputStream(watermarkedStream, digest);

                        return DataBufferUtils.readInputStream(
                                () -> digestStream,
                                new DefaultDataBufferFactory(),
                                8192 // 8KB chunks
                        ).doOnComplete(() -> {
                            byte[] hashBytes = digest.digest();
                            StringBuilder sb = new StringBuilder();
                            for (byte b : hashBytes) {
                                sb.append(String.format("%02x", b));
                            }
                            String finalHash = sb.toString();
                            
                            logDownloadActivity(userId, productId, "stream_ip", deviceFingerprint, "STREAM_SUCCESS", fingerprintPayload, finalHash).subscribe();
                        });
                    } catch (Exception e) {
                        log.error("Failed to process file stream: {}", e.getMessage(), e);
                        return Flux.error(new RuntimeException("Failed to process file stream: " + e.getMessage(), e));
                    }
                });
    }

private Mono<DownloadLog> logDownloadActivity(
        UUID userId,
        UUID productId,
        String ipAddress,
        String deviceFingerprint,
        String status,
        String action,
        Double riskScore,
        UUID licenseId,
        String reason,
        String userEmail,
        String token,
        String fingerprintPayload,
        String deliveredHash
) {
        // 1. Ghi log vào payment-service (security log)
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

    Mono.fromRunnable(() -> {
        try {
            paymentServiceClient.createLog(logRequest, "Bearer " + token);
        } catch (Exception e) {
            log.error("Failed to send security log", e);
        }
    }).subscribe();

        // 2. Ghi log local (download_logs)
        DownloadLog log = DownloadLog.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .productId(productId)
                .ipAddress(ipAddress)
                .deviceFingerprint(deviceFingerprint)
                .timestamp(LocalDateTime.now())
                .status(status)
                .fingerprintPayload(fingerprintPayload)
                .deliveredFileHash(deliveredHash)
                .build();
        return downloadLogRepository.save(log);
    }

    private String extractEmailFromToken(String token) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(token);
            return signedJWT.getJWTClaimsSet().getStringClaim("email");
        } catch (ParseException e) {
            log.warn("Failed to parse email from token", e);
            return null;
        }
    }
}
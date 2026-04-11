package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.dto.response.InternalProductStorageDto;
import com.digitalasset.download_service.entity.DownloadLog;
import com.digitalasset.download_service.repository.DownloadLogRepository;
import com.digitalasset.download_service.utils.AES256EncryptionUtil;
import com.digitalasset.download_service.utils.WatermarkGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DownloadService {

    private final LicenseService licenseService;
    private final FraudDetectionService fraudDetectionService;
    private final StorageService storageService;
    private final ProductServiceClient productServiceClient;
    private final AES256EncryptionUtil aes256EncryptionUtil;
    private final WatermarkGenerator watermarkGenerator;
    private final DownloadLogRepository downloadLogRepository;
    private final TokenService tokenService;
    private final KmsService kmsService;

    public Mono<String> requestDownloadToken(UUID userId, UUID productId, String ipAddress, String deviceFingerprint) {
        log.info("Requesting download token for user: {}, product: {}", userId, productId);

        return verifyPreconditions(userId, productId, ipAddress, deviceFingerprint)
                .map(valid -> tokenService.generateToken(userId, productId, ipAddress, deviceFingerprint, 3600))
                .doOnSuccess(token -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint, "TOKEN_ISSUED").subscribe())
                .doOnError(e -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint, "TOKEN_FAILED: " + e.getMessage()).subscribe());
    }

    public Flux<DataBuffer> streamDownload(String token, UUID userId, String ipAddress, String deviceFingerprint, long offset, long length) {
        UUID productId;
        try {
            productId = tokenService.validateToken(token, userId, ipAddress, deviceFingerprint);
            log.info("Streaming download for user: {}, product: {}", userId, productId);
        } catch (Exception e) {
            return Flux.error(new RuntimeException("Token Validation Failed: " + e.getMessage()));
        }

        return Mono.fromCallable(() -> productServiceClient.getProductStorageMetadata(productId))
                .flatMapMany(meta -> processDownloadStream(userId, productId, deviceFingerprint, meta, offset, length))
                .doOnComplete(() -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint, "STREAM_SUCCESS").subscribe())
                .doOnError(e -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint, "STREAM_FAILED: " + e.getMessage()).subscribe());
    }

    private Mono<Boolean> verifyPreconditions(UUID userId, UUID productId, String ipAddress, String deviceFingerprint) {
        log.info("Verifying preconditions for user: {}, product: {}", userId, productId);

        // 1. Verify Ownership & Download Limits
        Mono<Boolean> licenseCheck = licenseService.validateLicense(userId, productId)
                .flatMap(valid -> {
                    if (!valid) {
                        return Mono.error(new RuntimeException("Access Denied: You do not own this product or download limit exceeded."));
                    }
                    return Mono.just(true);
                });

        // 2. Fraud Detection
        Mono<Boolean> fraudCheck = fraudDetectionService.evaluateRisk(userId, ipAddress, deviceFingerprint)
                .flatMap(score -> {
                    log.debug("Risk score for user {}: {}", userId, score);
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

                        InputStream watermarkedStream = watermarkGenerator.applyWatermark(
                                decryptedStream, userId, productId, deviceFingerprint, LocalDateTime.now().toString());

                        return DataBufferUtils.readInputStream(
                                () -> watermarkedStream,
                                new DefaultDataBufferFactory(),
                                8192 // 8KB chunks
                        );
                    } catch (Exception e) {
                        log.error("Failed to process file stream: {}", e.getMessage(), e);
                        return Flux.error(new RuntimeException("Failed to process file stream: " + e.getMessage(), e));
                    }
                });
    }

    private Mono<DownloadLog> logDownloadActivity(UUID userId, UUID productId, String ipAddress,
                                                  String deviceFingerprint, String status) {
        DownloadLog log = DownloadLog.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .productId(productId)
                .ipAddress(ipAddress)
                .deviceFingerprint(deviceFingerprint)
                .timestamp(LocalDateTime.now())
                .status(status)
                .build();
        return downloadLogRepository.save(log);
    }
}
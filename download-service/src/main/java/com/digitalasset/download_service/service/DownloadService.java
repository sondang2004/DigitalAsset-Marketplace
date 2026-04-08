package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.dto.response.InternalProductStorageDto;
import com.digitalasset.download_service.dto.response.LicenseValidationResponse;
import com.digitalasset.download_service.entity.DownloadLog;
import com.digitalasset.download_service.repository.DownloadLogRepository;
import com.digitalasset.download_service.utils.AES256EncryptionUtil;
import com.digitalasset.download_service.utils.WatermarkGenerator;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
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

    public DownloadService(
            LicenseService licenseService,
            FraudDetectionService fraudDetectionService,
            StorageService storageService,
            ProductServiceClient productServiceClient,
            AES256EncryptionUtil aes256EncryptionUtil,
            WatermarkGenerator watermarkGenerator,
            DownloadLogRepository downloadLogRepository,
            TokenService tokenService,
            KmsService kmsService) {
        this.licenseService = licenseService;
        this.fraudDetectionService = fraudDetectionService;
        this.storageService = storageService;
        this.productServiceClient = productServiceClient;
        this.aes256EncryptionUtil = aes256EncryptionUtil;
        this.watermarkGenerator = watermarkGenerator;
        this.downloadLogRepository = downloadLogRepository;
        this.tokenService = tokenService;
        this.kmsService = kmsService;
    }

    public Mono<String> requestDownloadToken(UUID userId, UUID productId, String ipAddress, String deviceFingerprint) {
        return verifyPreconditions(userId, productId, ipAddress, deviceFingerprint)
                .map(valid -> tokenService.generateToken(userId, productId, ipAddress, deviceFingerprint, 3600))
                .doOnSuccess(token -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint, "TOKEN_ISSUED").subscribe())
                .doOnError(e -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint, "TOKEN_FAILED: " + e.getMessage()).subscribe());
    }

    public Flux<DataBuffer> streamDownload(String token, UUID userId, String ipAddress, String deviceFingerprint, long offset, long length) {
        UUID productId;
        try {
            productId = tokenService.validateToken(token, userId, ipAddress, deviceFingerprint);
        } catch (Exception e) {
            return Flux.error(new RuntimeException("Token Validation Failed: " + e.getMessage()));
        }

        return Mono.fromCallable(() -> productServiceClient.getProductStorageMetadata(productId))
                .flatMapMany(meta -> processDownloadStream(userId, productId, deviceFingerprint, meta, offset, length))
                .doOnComplete(() -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint, "STREAM_SUCCESS").subscribe())
                .doOnError(e -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint, "STREAM_FAILED: " + e.getMessage()).subscribe());
    }

    private Mono<Boolean> verifyPreconditions(UUID userId, UUID productId, String ipAddress, String deviceFingerprint) {
        // 1. Verify Ownership & License Limits
        Mono<Boolean> licenseCheck = licenseService.validateLicense(userId, productId)
                .flatMap(validation -> {
                    if (!validation.isValid()) {
                        return Mono.error(new RuntimeException("Access Denied: You do not own this product or license is invalid."));
                    }
                    if (validation.getCurrentDownloads() >= validation.getMaxDownloads()) {
                        return Mono.error(new RuntimeException("Download Limit Exceeded. You have reached the maximum allowed downloads for this license."));
                    }
                    return Mono.just(true);
                });

        // 2. Fraud Detection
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
        
        String plainAssetKey = kmsService.decryptAssetKey(meta.getEncryptedAssetKey());

        return storageService.fetchFileStream(meta.getObjectKey(), offset, length)
                .flatMapMany(encryptedStream -> {
                    try {
                        InputStream decryptedStream = aes256EncryptionUtil.decryptStreamWithKey(encryptedStream, plainAssetKey);
                        InputStream watermarkedStream = watermarkGenerator.applyWatermark(
                                decryptedStream, userId, productId, deviceFingerprint, LocalDateTime.now().toString());

                        return DataBufferUtils.readInputStream(
                                () -> watermarkedStream,
                                new DefaultDataBufferFactory(),
                                4096 // 4KB chunks
                        );
                    } catch (Exception e) {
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

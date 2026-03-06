package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.dto.response.ProductMetadataResponse;
import com.digitalasset.download_service.entity.DownloadLog;
import com.digitalasset.download_service.repository.DownloadLimitRepository;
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
        private final DownloadLimitRepository downloadLimitRepository;

        public DownloadService(
                        LicenseService licenseService,
                        FraudDetectionService fraudDetectionService,
                        StorageService storageService,
                        ProductServiceClient productServiceClient,
                        AES256EncryptionUtil aes256EncryptionUtil,
                        WatermarkGenerator watermarkGenerator,
                        DownloadLogRepository downloadLogRepository,
                        DownloadLimitRepository downloadLimitRepository) {
                this.licenseService = licenseService;
                this.fraudDetectionService = fraudDetectionService;
                this.storageService = storageService;
                this.productServiceClient = productServiceClient;
                this.aes256EncryptionUtil = aes256EncryptionUtil;
                this.watermarkGenerator = watermarkGenerator;
                this.downloadLogRepository = downloadLogRepository;
                this.downloadLimitRepository = downloadLimitRepository;
        }

        /**
         * Core orchestrator: Check ownership, risk, rate limits, fetch MinIO Stream,
         * decrypt, watermark, and map to reactive Flux Buffer.
         */
        public Flux<DataBuffer> initiateDownload(UUID userId, UUID productId, String ipAddress,
                        String deviceFingerprint,
                        long rangeOffset, long rangeLength) {
                return verifyPreconditions(userId, productId, ipAddress, deviceFingerprint)
                                .flatMapMany(productMeta -> processDownloadStream(userId, productId, deviceFingerprint,
                                                productMeta,
                                                rangeOffset, rangeLength))
                                .doOnComplete(() -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint,
                                                "SUCCESS")
                                                .subscribe())
                                .doOnError(e -> logDownloadActivity(userId, productId, ipAddress, deviceFingerprint,
                                                "FAILED: " + e.getMessage()).subscribe());
        }

        private Mono<ProductMetadataResponse> verifyPreconditions(UUID userId, UUID productId, String ipAddress,
                        String deviceFingerprint) {
                // 1. Verify Ownership & License
                Mono<Boolean> licenseCheck = licenseService.verifyOwnership(userId, productId)
                                .flatMap(owns -> {
                                        if (!owns)
                                                return Mono.error(new RuntimeException(
                                                                "Access Denied: You do not own this product."));
                                        return Mono.just(true);
                                });

                // 2. Fraud Detection
                Mono<Boolean> fraudCheck = fraudDetectionService.evaluateRisk(userId, ipAddress, deviceFingerprint)
                                .flatMap(score -> {
                                        if (score > 0.9)
                                                return Mono.error(new RuntimeException(
                                                                "Account Suspended due to suspicious activity.")); // Should
                                                                                                                   // also
                                                                                                                   // call
                                                                                                                   // UserService
                                                                                                                   // realistically
                                        if (score > 0.7)
                                                return Mono.error(new RuntimeException(
                                                                "Download Blocked: Unusual activity detected."));
                                        return Mono.just(true);
                                });

                // 3. Product Metadata
                Mono<ProductMetadataResponse> productMetaCheck = Mono
                                .fromCallable(() -> productServiceClient.getProductInternalMetadata(productId))
                                .filter(ApiResponse::isSuccess)
                                .map(ApiResponse::getResult)
                                .switchIfEmpty(Mono.error(new RuntimeException("Product not found or not ACTIVE.")));

                // Combine Preconditions
                return Mono.zip(licenseCheck, fraudCheck, productMetaCheck)
                                .map(tuple -> tuple.getT3());
        }

        private Flux<DataBuffer> processDownloadStream(UUID userId, UUID productId, String deviceFingerprint,
                        ProductMetadataResponse meta, long rangeOffset, long rangeLength) {
                return licenseService.getLicenseKey(userId, productId)
                                .flatMapMany(licenseKey -> storageService
                                                .fetchFileStream(meta.getInternalLocationPath(), rangeOffset,
                                                                rangeLength)
                                                .flatMapMany(encryptedStream -> {
                                                        try {
                                                                InputStream decryptedStream = aes256EncryptionUtil
                                                                                .decryptStream(encryptedStream);
                                                                InputStream watermarkedStream = watermarkGenerator
                                                                                .applyWatermark(
                                                                                                decryptedStream, userId,
                                                                                                licenseKey,
                                                                                                deviceFingerprint,
                                                                                                LocalDateTime.now()
                                                                                                                .toString());

                                                                // Convert Blocking InputStream to Reactive Non-Blocking
                                                                // Flux
                                                                return DataBufferUtils.readInputStream(
                                                                                () -> watermarkedStream,
                                                                                new DefaultDataBufferFactory(),
                                                                                4096 // 4KB chunk size
                                                                );
                                                        } catch (Exception e) {
                                                                return Flux.error(
                                                                                new RuntimeException(
                                                                                                "Failed to process file stream: "
                                                                                                                + e.getMessage(),
                                                                                                e));
                                                        }
                                                }));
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

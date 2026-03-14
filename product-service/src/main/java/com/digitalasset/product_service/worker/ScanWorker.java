package com.digitalasset.product_service.worker;

import com.digitalasset.product_service.dto.FileScanJobMessage;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileScanLog;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.repository.FileRepository;
import com.digitalasset.product_service.repository.FileScanLogRepository;
import com.digitalasset.product_service.service.FileScanService;
import com.digitalasset.product_service.service.MinioService;
import com.digitalasset.product_service.service.FileProcessingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.io.FileInputStream;

@Component
@RequiredArgsConstructor
@Slf4j
public class ScanWorker {

    private final FileRepository fileRepository;
    private final MinioService minioService;
    private final FileScanService fileScanService;
    private final FileProcessingService fileProcessingService;
    private final FileScanLogRepository fileScanLogRepository;

    @Value("${minio.clean-bucket}")
    private String cleanBucket;

    @RabbitListener(queues = "${app.rabbitmq.scan-queue}")
    public void processScanJob(FileScanJobMessage message) {
        log.info("Received scan job for file UUID: {}", message.getFileUuid());

        FileEntity fileEntity = fileRepository.findByUuidAndStatus(message.getFileUuid(), FileStatus.ACTIVE).orElse(null);
        if (fileEntity == null) {
            log.error("FileEntity not found for UUID: {}", message.getFileUuid());
            return;
        }

        if (!FileSecurityStatus.SCANNING.name().equals(fileEntity.getSecurityStatus())) {
            log.warn("File UUID {} is not in SCANNING state. Current state: {}", fileEntity.getUuid(),
                    fileEntity.getSecurityStatus());
            return;
        }

        File tempFile = null;
        try {
            // 1. Download from Quarantine Bucket to temp file
            log.info("Downloading file from quarantine bucket: {} / {}", fileEntity.getStorageBucket(),
                    fileEntity.getObjectKey());
            try (InputStream is = minioService.downloadStreamFromBucket(fileEntity.getStorageBucket(),
                    fileEntity.getObjectKey())) {
                tempFile = Files.createTempFile("scan-", fileEntity.getOriginalFilename()).toFile();
                Files.copy(is, tempFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            String oldStatus = fileEntity.getSecurityStatus();

            // 2. Scan the file
            fileScanService.scanFile(tempFile, fileEntity);

            String newStatus = fileEntity.getSecurityStatus();

            // 2.1 Audit Logging
            fileScanLogRepository.save(FileScanLog.builder()
                    .fileUuid(fileEntity.getUuid())
                    .scanEngine(fileEntity.getScanEngine())
                    .previousStatus(oldStatus)
                    .newStatus(newStatus)
                    .details(newStatus.equals(FileSecurityStatus.CLEAN.name()) ? "Scan passed successfully."
                            : "Infection or failure suspected.")
                    .build());

            // 3. Move to clean bucket if CLEAN
            if (FileSecurityStatus.CLEAN.name().equals(fileEntity.getSecurityStatus())) {
                log.info("File is CLEAN. Moving to clean bucket: {}", cleanBucket);

                // Upload to clean bucket
                try (InputStream uploadStream = new FileInputStream(tempFile)) {
                    minioService.uploadStreamToBucket(
                            cleanBucket,
                            uploadStream,
                            tempFile.length(),
                            fileEntity.getContentType(),
                            fileEntity.getObjectKey());
                }

                // Delete from quarantine bucket
                minioService.deleteObjectFromBucket(fileEntity.getStorageBucket(), fileEntity.getObjectKey());

                // Update FileEntity
                fileEntity.setStorageBucket(cleanBucket);
                String newUrl = minioService.getPresignedUrlFromBucket(cleanBucket, fileEntity.getObjectKey());
                fileEntity.setOriginalFileUrl(newUrl);

                // Phase 5: Asset Processing
                if (fileEntity.getContentType() != null && fileEntity.getContentType().startsWith("image/")) {
                    log.info("File is an image. Proceeding with Asset Processing.");
                    try {
                        String resizedUrl = fileProcessingService.generateAndUploadThumbnail(
                                tempFile, fileEntity.getObjectKey(), fileEntity.getContentType());
                        fileEntity.setResizedUrl(resizedUrl);

                        String watermarkUrl = fileProcessingService.generateAndUploadWatermark(
                                tempFile, fileEntity.getObjectKey(), fileEntity.getContentType());
                        fileEntity.setWatermarkUrl(watermarkUrl);
                    } catch (Exception e) {
                        log.error("Failed to process image assets for file UUID: {}", fileEntity.getUuid(), e);
                        // We continue even if asset processing fails, as the original is safe.
                    }
                }
            } else {
                log.warn("File is {}. Keeping in quarantine.", fileEntity.getSecurityStatus());
            }

            // 4. Save entity
            fileRepository.save(fileEntity);

        } catch (Exception e) {
            log.error("Error processing scan job for file UUID: {}", message.getFileUuid(), e);
            String oldStatus = fileEntity.getSecurityStatus();
            fileEntity.setSecurityStatus(FileSecurityStatus.REJECTED.name());
            fileRepository.save(fileEntity);

            fileScanLogRepository.save(FileScanLog.builder()
                    .fileUuid(fileEntity.getUuid())
                    .scanEngine("System")
                    .previousStatus(oldStatus)
                    .newStatus(FileSecurityStatus.REJECTED.name())
                    .details("Exception during scan/processing: " + e.getMessage())
                    .build());
        } finally {
            if (tempFile != null && tempFile.exists()) {
                tempFile.delete();
            }
        }
    }
}

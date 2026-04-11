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

    // ⭐ Thêm bucket cho preview và source
    @Value("${minio.preview-bucket}")
    private String previewBucket;

    @Value("${minio.source-bucket}")
    private String sourceBucket;

    @RabbitListener(queues = "${app.rabbitmq.scan-queue}")
    public void processScanJob(FileScanJobMessage message) {
        log.info("📥 Received scan job for file UUID: {}", message.getFileUuid());

        FileEntity fileEntity = fileRepository.findByUuidAndStatus(message.getFileUuid(), FileStatus.ACTIVE).orElse(null);
        if (fileEntity == null) {
            log.error("❌ FileEntity not found for UUID: {}", message.getFileUuid());
            return;
        }

        if (!FileSecurityStatus.SCANNING.name().equals(fileEntity.getSecurityStatus())) {
            log.warn("⚠️ File UUID {} is not in SCANNING state. Current state: {}",
                    fileEntity.getUuid(), fileEntity.getSecurityStatus());
            return;
        }

        File tempFile = null;
        try {
            // ============ 1. DOWNLOAD FILE TỪ QUARANTINE ============
            log.info("📥 Downloading file from quarantine bucket: {} / {}",
                    fileEntity.getStorageBucket(), fileEntity.getObjectKey());

            try (InputStream is = minioService.downloadStreamFromBucket(fileEntity.getStorageBucket(),
                    fileEntity.getObjectKey())) {
                tempFile = Files.createTempFile("scan-",
                        getFileExtension(fileEntity.getOriginalFilename())).toFile();
                Files.copy(is, tempFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            String oldStatus = fileEntity.getSecurityStatus();

            // ============ 2. SCAN FILE ============
            log.info("🔍 Scanning file: {}", fileEntity.getOriginalFilename());
            fileScanService.scanFile(tempFile, fileEntity);

            String newStatus = fileEntity.getSecurityStatus();

            // ============ 2.1 AUDIT LOG ============
            fileScanLogRepository.save(FileScanLog.builder()
                    .fileUuid(fileEntity.getUuid())
                    .scanEngine(fileEntity.getScanEngine())
                    .previousStatus(oldStatus)
                    .newStatus(newStatus)
                    .details(newStatus.equals(FileSecurityStatus.CLEAN.name())
                            ? "✅ Scan passed successfully."
                            : "❌ Infection or failure suspected.")
                    .build());

            // ============ 3. XỬ LÝ NẾU FILE CLEAN ============
            if (FileSecurityStatus.CLEAN.name().equals(fileEntity.getSecurityStatus())) {
                log.info("✅ File is CLEAN. Processing based on file type: {}", fileEntity.getFileType());

                // ⭐ Xác định bucket đích dựa trên fileType
                String destinationBucket;
                if ("PREVIEW".equals(fileEntity.getFileType())) {
                    destinationBucket = previewBucket;   // digital-assets-preview
                    log.info("📁 Moving PREVIEW file to bucket: {}", destinationBucket);
                } else {
                    destinationBucket = sourceBucket;    // digital-assets-source
                    log.info("📦 Moving SOURCE file to bucket: {}", destinationBucket);
                }

                // 3.1 Upload lên destination bucket
                try (InputStream uploadStream = new FileInputStream(tempFile)) {
                    minioService.uploadStreamToBucket(
                            destinationBucket,
                            uploadStream,
                            tempFile.length(),
                            fileEntity.getContentType(),
                            fileEntity.getObjectKey());
                }

                // 3.2 Xóa khỏi quarantine bucket
                minioService.deleteObjectFromBucket(fileEntity.getStorageBucket(), fileEntity.getObjectKey());

                // 3.3 Cập nhật FileEntity
                fileEntity.setStorageBucket(destinationBucket);
                String newUrl = minioService.getPresignedUrlFromBucket(destinationBucket, fileEntity.getObjectKey());
                fileEntity.setOriginalFileUrl(newUrl);

                // ============ 4. ASSET PROCESSING (CHỈ CHO PREVIEW FILES) ============
                // ⭐ CHỈ xử lý thumbnail/watermark cho PREVIEW files, SOURCE files thì bỏ qua
                if ("PREVIEW".equals(fileEntity.getFileType())) {
                    String contentType = fileEntity.getContentType();

                    if (contentType != null) {
                        try {
                            // XỬ LÝ ẢNH
                            if (contentType.startsWith("image/")) {
                                log.info("🖼️ Processing IMAGE assets for preview file: {}", fileEntity.getUuid());

                                String resizedUrl = fileProcessingService.generateAndUploadThumbnail(
                                        tempFile, fileEntity.getObjectKey(), contentType);
                                fileEntity.setResizedUrl(resizedUrl);
                                log.info("   📸 Thumbnail: {}", resizedUrl != null ? "created" : "failed");

                                String watermarkUrl = fileProcessingService.generateAndUploadWatermark(
                                        tempFile, fileEntity.getObjectKey(), contentType);
                                fileEntity.setWatermarkUrl(watermarkUrl);
                                log.info("   💧 Watermark: {}", watermarkUrl != null ? "created" : "failed");

                                // XỬ LÝ VIDEO
                            } else if (contentType.startsWith("video/")) {
                                log.info("🎬 Processing VIDEO assets for preview file: {}", fileEntity.getUuid());

                                if (fileProcessingService.isFfmpegAvailable()) {
                                    log.info("   🎥 FFmpeg available, processing video...");

                                    String thumbnailUrl = fileProcessingService.generateVideoThumbnail(
                                            tempFile, fileEntity.getObjectKey(), contentType);
                                    fileEntity.setResizedUrl(thumbnailUrl);
                                    log.info("   📸 Video thumbnail: {}", thumbnailUrl != null ? "created" : "failed");

                                    String watermarkUrl = fileProcessingService.generateAndUploadWatermarkForVideo(
                                            tempFile, fileEntity.getObjectKey(), contentType);
                                    fileEntity.setWatermarkUrl(watermarkUrl);
                                    log.info("   💧 Video watermark: {}", watermarkUrl != null ? "created" : "failed");

                                } else {
                                    log.warn("⚠️ FFmpeg not installed! Cannot process video: {}", fileEntity.getUuid());
                                }
                            } else {
                                log.info("📄 Skipping asset processing for content type: {}", contentType);
                            }
                        } catch (Exception e) {
                            log.error("❌ Failed to process assets for file: {}", fileEntity.getUuid(), e);
                        }
                    }
                } else {
                    log.info("📦 SOURCE file will NOT be watermarked or resized: {}", fileEntity.getUuid());
                }

            } else {
                log.warn("⚠️ File is {}. Keeping in quarantine.", fileEntity.getSecurityStatus());
            }

            // ============ 5. LƯU ENTITY ============
            fileRepository.save(fileEntity);
            log.info("✅ Scan job completed for file UUID: {}", fileEntity.getUuid());

        } catch (Exception e) {
            log.error("❌ Error processing scan job for file UUID: {}", message.getFileUuid(), e);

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
                log.debug("Temporary file deleted");
            }
        }
    }

    /**
     * Lấy phần mở rộng của file
     */
    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return ".tmp";
        }
        return filename.substring(filename.lastIndexOf("."));
    }
}
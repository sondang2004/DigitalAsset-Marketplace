package com.digitalasset.product_service.service;

import com.digitalasset.product_service.client.DownloadServiceClient;
import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.exception.ErrorCode;
import com.digitalasset.product_service.repository.FileRepository;
import com.digitalasset.product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageService {

    private final FileRepository fileRepository;
    private final MinioService minioService;
    private final ProductRepository productRepository;
    private final FileValidationService fileValidationService;
    private final ScanMessagePublisher scanMessagePublisher;
    private final DownloadServiceClient downloadServiceClient;
    private final PaymentServiceClient paymentServiceClient;

    @Value("${minio.quarantine-bucket}")
    private String quarantineBucket;

    @Value("${minio.source-bucket}")
    private String sourceBucket;

    @Value("${minio.preview-bucket}")
    private String previewBucket;

    /**
     * Upload + xử lý theo fileType (PREVIEW hoặc SOURCE)
     */
    @Transactional
    public FileEntity uploadAndProcessFile(
            UUID productId,
            MultipartFile file,
            String fileType) {
        try {
            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            // Validate theo fileType
            fileValidationService.validateFileForType(file, fileType);

            UUID fileUuid = UUID.randomUUID();
            String originalFilename = file.getOriginalFilename();

            // Read file ONCE
            byte[] fileBytes = file.getBytes();

            // Calculate SHA-256 checksum
            String fileHash = calculateSha256(fileBytes);

            //Kiểm tra đã từng phân phối chưa
            if ("SOURCE".equals(fileType)) {
                ApiResponse<Boolean> hashCheck = downloadServiceClient.checkFileHash(fileHash);
                if (hashCheck != null && Boolean.TRUE.equals(hashCheck.getResult())) {
                    throw new AppException(ErrorCode.FILE_ALREADY_DELIVERED);
                }
            }

            String objectKey = fileUuid + "/" + originalFilename;

            // Upload to Quarantine
            minioService.uploadStreamToBucket(
                    quarantineBucket,
                    new ByteArrayInputStream(fileBytes),
                    fileBytes.length,
                    file.getContentType(),
                    objectKey);

            String originalUrl = minioService.getPresignedUrlFromBucket(quarantineBucket, objectKey);

            // Save DB
            FileEntity fileEntity = FileEntity.builder()
                    .uuid(fileUuid)
                    .product(product)
                    .fileType(fileType)
                    .originalFilename(originalFilename)
                    .storedFilename(originalFilename)
                    .objectKey(objectKey)
                    .storageBucket(quarantineBucket)
                    .contentType(file.getContentType())
                    .fileSize((long) fileBytes.length)
                    .fileHash(fileHash)
                    .originalFileUrl(originalUrl)
                    .securityStatus(FileSecurityStatus.SCANNING.name())
                    .build();

            FileEntity savedEntity = fileRepository.save(fileEntity);

            // Publish scan job
            scanMessagePublisher.publishScanJob(savedEntity.getUuid());

            return savedEntity;

        } catch (Exception e) {
            log.error("File upload failed", e);
            throw new RuntimeException("File upload process failed", e);
        }
    }

    private String calculateSha256(byte[] data) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] encodedhash = digest.digest(data);
        return bytesToHex(encodedhash);
    }

    private String bytesToHex(byte[] hash) {
        StringBuilder hexString = new StringBuilder(2 * hash.length);
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }

    // =========================================================
    // READ
    // =========================================================

    @Transactional(readOnly = true)
    public List<FileEntity> getAllFiles() {
        return fileRepository.findAll();
    }

    @Transactional(readOnly = true)
    public FileEntity getFile(UUID uuid) {
        return fileRepository.findByUuidAndStatus(uuid, FileStatus.ACTIVE)
                .orElseThrow(() -> new RuntimeException("File not found"));
    }

    @Transactional(readOnly = true)
    public List<FileEntity> getFilesByProduct(UUID productId) {
        return fileRepository.findByProductIdAndStatus(productId, FileStatus.ACTIVE);
    }

    // ⭐ Thêm method lấy SOURCE files
    @Transactional(readOnly = true)
    public List<FileEntity> getSourceFilesByProduct(UUID productId) {
        return fileRepository.findByProductIdAndFileTypeAndStatus(
                productId,
                "SOURCE",
                FileStatus.ACTIVE
        );
    }

    // ⭐ Thêm method lấy PREVIEW files
    @Transactional(readOnly = true)
    public List<FileEntity> getPreviewFilesByProduct(UUID productId) {
        return fileRepository.findByProductIdAndFileTypeAndStatus(
                productId,
                "PREVIEW",
                FileStatus.ACTIVE
        );
    }

    // =========================================================
    // UPDATE
    // =========================================================

    @Transactional
    public FileEntity updateFile(UUID uuid, MultipartFile newFile) {
        FileEntity oldFile = getFile(uuid);
        UUID productId = oldFile.getProduct().getId();
        String fileType = oldFile.getFileType();
        deleteFile(uuid);
        return uploadAndProcessFile(productId, newFile, fileType);
    }

    // =========================================================
    // DELETE
    // =========================================================

    @Transactional
    public void deleteFile(UUID uuid) {
        FileEntity fileEntity = getFile(uuid);

        log.info("Deleting file: uuid={}, storageBucket={}, objectKey={}, fileType={}",
                uuid, fileEntity.getStorageBucket(), fileEntity.getObjectKey(), fileEntity.getFileType());

        // Xóa file mới (có storageBucket)
        if (fileEntity.getStorageBucket() != null && fileEntity.getObjectKey() != null) {
            try {
                minioService.deleteObjectFromBucket(fileEntity.getStorageBucket(), fileEntity.getObjectKey());
                log.info("Deleted from bucket: {}", fileEntity.getStorageBucket());
            } catch (Exception e) {
                log.error("Failed to delete from bucket {}: {}", fileEntity.getStorageBucket(), e.getMessage());
                // Không throw exception để vẫn có thể xóa record trong DB
            }
        }

        if ("PREVIEW".equals(fileEntity.getFileType()) && "digital-assets-preview".equals(fileEntity.getStorageBucket())) {
            String baseKey = fileEntity.getObjectKey();
            String watermarkKey = baseKey.replace("original_", "watermark_");
            String resizedKey = baseKey.replace("original_", "resized_");

            try {
                minioService.deleteObjectFromBucket("digital-assets-preview", watermarkKey);
                log.info("Deleted watermark: {}", watermarkKey);
            } catch (Exception e) {
                log.warn("Failed to delete watermark: {}", e.getMessage());
            }

            try {
                minioService.deleteObjectFromBucket("digital-assets-preview", resizedKey);
                log.info("Deleted resized: {}", resizedKey);
            } catch (Exception e) {
                log.warn("Failed to delete resized: {}", e.getMessage());
            }
        }

        fileEntity.setStatus(FileStatus.DELETED);
        fileRepository.save(fileEntity);
        log.info("File marked as DELETED in database: {}", uuid);
    }

    // =========================================================
    // SECURE DOWNLOAD URL
    // =========================================================

    @Transactional(readOnly = true)
    public String getSecureDownloadUrl(UUID uuid, String userId) {
        FileEntity fileEntity = getFile(uuid);
        Product product = fileEntity.getProduct();

        boolean isOwned = paymentServiceClient.checkOwnership(product.getId(), userId);
        if (!isOwned) {
            if (product.getStatus() != ProductStatus.APPROVED) {
                throw new RuntimeException("Product is not approved yet");
            }
            if (!"PREVIEW".equals(fileEntity.getFileType())) {
                throw new RuntimeException("You don't have permission to download this file");
            }
        }

        // Lấy bucket thực tế từ file (có thể là quarantine, source, preview)
        String targetBucket = fileEntity.getStorageBucket();
        if (targetBucket == null || targetBucket.isEmpty()) {
            // Fallback nếu chưa có (cho các file cũ)
            if ("PREVIEW".equals(fileEntity.getFileType())) {
                targetBucket = previewBucket;
            } else {
                targetBucket = sourceBucket;
            }
        }

        String objectKey = fileEntity.getObjectKey();
        if (objectKey == null || objectKey.isEmpty()) {
            throw new RuntimeException("Object key is null or empty for file: " + uuid);
        }
        if (objectKey.startsWith("/")) {
            objectKey = objectKey.substring(1);
        }

        return minioService.getPresignedUrlFromBucket(targetBucket, objectKey, 24, TimeUnit.HOURS);
    }
}
package com.digitalasset.product_service.service;

import com.digitalasset.product_service.client.DownloadServiceClient;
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

        // Xóa file mới (có storageBucket)
        if (fileEntity.getStorageBucket() != null && fileEntity.getObjectKey() != null) {
            minioService.deleteObjectFromBucket(fileEntity.getStorageBucket(), fileEntity.getObjectKey());
            log.info("Deleted file from bucket: {}, key: {}", fileEntity.getStorageBucket(), fileEntity.getObjectKey());
        }

        // Xóa legacy files (cũ) - chỉ log warning và bỏ qua
        if (fileEntity.getStoredFilename() != null && fileEntity.getStorageBucket() == null) {
            log.warn("Legacy file without bucket info, skipping deletion: {}", fileEntity.getStoredFilename());
        }

        fileEntity.setStatus(FileStatus.DELETED);
        fileRepository.save(fileEntity);
    }

    // =========================================================
    // SECURE DOWNLOAD URL
    // =========================================================

    @Transactional(readOnly = true)
    public String getSecureDownloadUrl(UUID uuid) {
        FileEntity fileEntity = getFile(uuid);

        // Kiểm tra product đã APPROVED chưa
        if (fileEntity.getProduct().getStatus() != ProductStatus.APPROVED) {
            throw new RuntimeException("Product is not approved yet");
        }

        // Kiểm tra security status
        if (!FileSecurityStatus.CLEAN.name().equals(fileEntity.getSecurityStatus())) {
            throw new RuntimeException("Cannot download file: Security status is " + fileEntity.getSecurityStatus());
        }

        // Xác định bucket đích
        String targetBucket;
        if ("PREVIEW".equals(fileEntity.getFileType())) {
            targetBucket = previewBucket;
        } else {
            targetBucket = sourceBucket;
        }

        // Tạo presigned URL với expiry 24h
        return minioService.getPresignedUrlFromBucket(
                targetBucket,
                fileEntity.getObjectKey(),
                24, TimeUnit.HOURS
        );
    }
}
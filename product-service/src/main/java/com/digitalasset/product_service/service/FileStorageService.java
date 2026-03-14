package com.digitalasset.product_service.service;

import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.repository.FileRepository;
import com.digitalasset.product_service.repository.ProductRepository;
import com.digitalasset.product_service.service.ScanMessagePublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageService {

    private final FileRepository fileRepository;
    private final MinioService minioService;
    private final FileProcessingService fileProcessingService;
    private final ProductRepository productRepository;
    private final FileValidationService fileValidationService;
    private final ScanMessagePublisher scanMessagePublisher;

    @org.springframework.beans.factory.annotation.Value("${minio.quarantine-bucket}")
    private String quarantineBucket;

    /**
     * Upload + watermark + resize + save DB
     */
    @Transactional
    public FileEntity uploadAndProcessFile(
            UUID productId,
            MultipartFile file,
            String fileType) {
        try {

            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            fileValidationService.validateFile(file);

            UUID fileUuid = UUID.randomUUID();
            String originalFilename = file.getOriginalFilename();
            String formatName = fileProcessingService.getFormatName(originalFilename);

            // Read file ONCE
            byte[] fileBytes = file.getBytes();

            // Calculate SHA-256 checksum
            String fileHash = calculateSha256(fileBytes);

            String objectKey = fileUuid + "/" + originalFilename;

            // ---------- Upload to Quarantine ----------
            minioService.uploadStreamToBucket(
                    quarantineBucket,
                    new ByteArrayInputStream(fileBytes),
                    fileBytes.length,
                    file.getContentType(),
                    objectKey);

            // Phase 2: Do not watermark/resize yet, wait for scan

            // ---------- URLs ----------
            String originalUrl = minioService.getPresignedUrlFromBucket(quarantineBucket, objectKey);

            // ---------- Save DB ----------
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

            // Publish Phase 4 Async Event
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

    /**
     * ⭐ METHOD CONTROLLER ĐANG GỌI
     */
    @Transactional(readOnly = true)
    public List<FileEntity> getFilesByProduct(UUID productId) {
        return fileRepository.findByProductIdAndStatus(productId, FileStatus.ACTIVE);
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

        if (fileEntity.getStorageBucket() != null && fileEntity.getObjectKey() != null) {
            minioService.deleteObjectFromBucket(fileEntity.getStorageBucket(), fileEntity.getObjectKey());
        }

        // Keep backwards compatibility for old uploads
        if (fileEntity.getStoredFilename() != null && fileEntity.getStorageBucket() == null) {
            String baseName = fileEntity.getStoredFilename().replace("original_", "");
            minioService.deleteObject(fileEntity.getStoredFilename());
            minioService.deleteObject("watermark_" + baseName);
            minioService.deleteObject("resized_" + baseName);
        }

        fileEntity.setStatus(FileStatus.DELETED);
        fileRepository.save(fileEntity);
    }

    // =========================================================
    // DOWNLOAD
    // =========================================================

    public InputStream downloadFile(String filename) {
        return minioService.downloadStream(filename);
    }

    // =========================================================
    // SECURE DOWNLOAD URL
    // =========================================================

    @Transactional(readOnly = true)
    public String getSecureDownloadUrl(UUID uuid) {
        FileEntity fileEntity = getFile(uuid);

        if (!FileSecurityStatus.CLEAN.name().equals(fileEntity.getSecurityStatus())) {
            throw new RuntimeException("Cannot download file: Security status is " + fileEntity.getSecurityStatus());
        }

        if (fileEntity.getStorageBucket() != null && fileEntity.getObjectKey() != null) {
            return minioService.getPresignedUrlFromBucket(fileEntity.getStorageBucket(), fileEntity.getObjectKey());
        }

        // Fallback for older uploads
        if (fileEntity.getStoredFilename() != null) {
            return minioService.getPresignedUrl(fileEntity.getStoredFilename());
        }

        throw new RuntimeException("File storage details are missing");
    }
}

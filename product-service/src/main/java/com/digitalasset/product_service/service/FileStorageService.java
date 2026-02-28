package com.digitalasset.product_service.service;

import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.repository.FileRepository;
import com.digitalasset.product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageService {

    private final FileRepository fileRepository;
    private final MinioService minioService;
    private final ImageProcessingService imageProcessingService;
    private final ProductRepository productRepository;

    /**
     * Upload + watermark + resize + save DB
     */
    @Transactional
    public FileEntity uploadAndProcessFile(
            UUID productId,
            MultipartFile file,
            String fileType
    ) {
        try {

            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            UUID fileUuid = UUID.randomUUID();
            String originalFilename = file.getOriginalFilename();
            String formatName = imageProcessingService.getFormatName(originalFilename);

            // Read file ONCE
            byte[] fileBytes = file.getBytes();

            String originalKey = "original_" + fileUuid + "_" + originalFilename;
            String watermarkKey = "watermark_" + fileUuid + "_" + originalFilename;
            String resizedKey = "resized_" + fileUuid + "_" + originalFilename;

            // ---------- Upload original ----------
            minioService.uploadStream(
                    new ByteArrayInputStream(fileBytes),
                    fileBytes.length,
                    file.getContentType(),
                    originalKey
            );

            // ---------- Watermark ----------
            try (InputStream watermarkStream =
                         imageProcessingService.addWatermark(
                                 new ByteArrayInputStream(fileBytes),
                                 formatName)) {

                minioService.uploadStream(
                        watermarkStream,
                        -1,
                        file.getContentType(),
                        watermarkKey
                );
            }

            // ---------- Resize ----------
            try (InputStream resizedStream =
                         imageProcessingService.resizeImage(
                                 new ByteArrayInputStream(fileBytes),
                                 formatName)) {

                minioService.uploadStream(
                        resizedStream,
                        -1,
                        file.getContentType(),
                        resizedKey
                );
            }

            // ---------- URLs ----------
            String originalUrl = minioService.getPresignedUrl(originalKey);
            String watermarkUrl = minioService.getPresignedUrl(watermarkKey);
            String resizedUrl = minioService.getPresignedUrl(resizedKey);

            // ---------- Save DB ----------
            FileEntity fileEntity = FileEntity.builder()
                    .uuid(fileUuid)
                    .product(product)
                    .fileType(fileType)
                    .originalFilename(originalFilename)
                    .storedFilename(originalKey)
                    .contentType(file.getContentType())
                    .fileSize((long) fileBytes.length)
                    .originalFileUrl(originalUrl)
                    .watermarkUrl(watermarkUrl)
                    .resizedUrl(resizedUrl)
                    .build();

            return fileRepository.save(fileEntity);

        } catch (Exception e) {
            log.error("File upload failed", e);
            throw new RuntimeException("File upload process failed", e);
        }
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
        return fileRepository.findByUuid(uuid)
                .orElseThrow(() -> new RuntimeException("File not found"));
    }

    /**
     * ⭐ METHOD CONTROLLER ĐANG GỌI
     */
    @Transactional(readOnly = true)
    public List<FileEntity> getFilesByProduct(UUID productId) {
        return fileRepository.findByProductId(productId);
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

        String baseName =
                fileEntity.getStoredFilename().replace("original_", "");

        String watermarkKey = "watermark_" + baseName;
        String resizedKey = "resized_" + baseName;

        minioService.deleteObject(fileEntity.getStoredFilename());
        minioService.deleteObject(watermarkKey);
        minioService.deleteObject(resizedKey);

        fileRepository.delete(fileEntity);
    }

    // =========================================================
    // DOWNLOAD
    // =========================================================

    public InputStream downloadFile(String filename) {
        return minioService.downloadStream(filename);
    }
}

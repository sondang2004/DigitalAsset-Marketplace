package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.FileInfoDto;
import com.digitalasset.product_service.dto.response.InternalProductStorageDto;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.exception.ErrorCode;
import com.digitalasset.product_service.service.FileStorageService;
import com.digitalasset.product_service.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/internal")
@RequiredArgsConstructor
public class InternalProductController {
    private final ProductService productService;
    private final FileStorageService fileStorageService;

    @GetMapping("/products/{productId}/storage")
    public InternalProductStorageDto getProductStorageMetadata(@PathVariable UUID productId) {
        log.info("Internal request: Getting storage metadata for product: {}", productId);

        Product product = productService.getProductById(productId);

        // Chỉ cho phép download sản phẩm đã được approve
        if (product.getStatus() != ProductStatus.APPROVED) {
            log.warn("Product {} is not approved, status: {}", productId, product.getStatus());
            throw new AppException(ErrorCode.PRODUCT_NOT_FOUND);
        }

        // Lấy SOURCE file (file gốc cho download)
        FileEntity sourceFile = product.getFiles().stream()
                .filter(f -> "SOURCE".equalsIgnoreCase(f.getFileType()))
                .findFirst()
                .orElse(null);

        // Nếu không có SOURCE file, lấy bất kỳ file ACTIVE nào
        if (sourceFile == null) {
            sourceFile = product.getFiles().stream()
                    .filter(f -> f.getStatus() == com.digitalasset.product_service.entity.FileStatus.ACTIVE)
                    .findFirst()
                    .orElseThrow(() -> {
                        log.error("No active file found for product: {}", productId);
                        return new AppException(ErrorCode.PRODUCT_NOT_FOUND);
                    });
        }

        log.info("Returning storage metadata for product: {}, bucket: {}, key: {}",
                productId, sourceFile.getStorageBucket(), sourceFile.getObjectKey());

        return InternalProductStorageDto.builder()
                .objectKey(sourceFile.getObjectKey())
                .storageBucket(sourceFile.getStorageBucket())
                .fileHash(sourceFile.getFileHash())
                .encryptedAssetKey(sourceFile.getEncryptedAssetKey())
                .contentType(sourceFile.getContentType())
                .fileSize(sourceFile.getFileSize())
                .originalFilename(sourceFile.getOriginalFilename())
                .build();
    }

    @GetMapping("/files/{fileUuid}/info")
    public FileInfoDto getFileInfo(@PathVariable UUID fileUuid) {
        log.info("Internal request: Getting file info for file: {}", fileUuid);
        FileEntity file = fileStorageService.getFile(fileUuid);
        Product product = file.getProduct();
        return FileInfoDto.builder()
                .productId(product.getId())
                .objectKey(file.getObjectKey())
                .storageBucket(file.getStorageBucket())
                .contentType(file.getContentType())
                .fileSize(file.getFileSize())
                .originalFilename(file.getOriginalFilename())
                .fileHash(file.getFileHash())
                .encryptedAssetKey(file.getEncryptedAssetKey())
                .build();
    }

    /**
     * Optional: Check if user has access to product (for Download Service)
     */
    @GetMapping("/products/{productId}/access/{userId}")
    public boolean checkProductAccess(@PathVariable UUID productId, @PathVariable String userId) {
        log.info("Internal request: Checking access for user {} to product {}", userId, productId);
        return productService.hasUserPurchasedProduct(productId, userId);
    }
}

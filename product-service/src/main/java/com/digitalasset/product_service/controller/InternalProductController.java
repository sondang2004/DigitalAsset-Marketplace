package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.InternalProductStorageDto;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/internal/products")
@RequiredArgsConstructor
public class InternalProductController {

    private final ProductService productService;

    @GetMapping("/{productId}/storage")
    public ResponseEntity<InternalProductStorageDto> getProductStorageMetadata(@PathVariable(name = "productId") UUID productId) {
        Product product = productService.getProductById(productId);
        
        // Find the active archive file for this product
        FileEntity archiveFile = product.getFiles().stream()
                .filter(f -> f.getStatus() == FileStatus.ACTIVE)
                .filter(f -> "PRODUCT_ARCHIVE".equals(f.getFileType()) || f.getFileType() == null || !f.getFileType().equals("THUMBNAIL"))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No active file found for product"));

        InternalProductStorageDto dto = InternalProductStorageDto.builder()
                .objectKey(archiveFile.getObjectKey())
                .storageBucket(archiveFile.getStorageBucket())
                .fileHash(archiveFile.getFileHash())
                .encryptedAssetKey(archiveFile.getEncryptedAssetKey())
                .build();

        return ResponseEntity.ok(dto);
    }
}

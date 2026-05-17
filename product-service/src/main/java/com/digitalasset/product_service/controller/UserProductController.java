package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.DownloadUrlResponse;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.service.FileStorageService;
import com.digitalasset.product_service.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/user/products")
@RequiredArgsConstructor
@PreAuthorize("hasRole('BUYER')")
@Tag(name = "User Product API", description = "Operations for users who purchased products")
public class UserProductController {
    private final ProductService productService;
    private final FileStorageService fileStorageService;

    @GetMapping("/{productId}/files/source")
    @Operation(summary = "Get download URLs for source files of purchased product")
    public ResponseEntity<List<DownloadUrlResponse>> getSourceDownloadUrls(
            @PathVariable UUID productId,
            @AuthenticationPrincipal Jwt jwt) {

        String userId = jwt.getSubject();
        Product product = productService.getProductById(productId);

        // Kiểm tra đã mua
        if (!productService.hasUserPurchasedProduct(productId, userId)) {
            throw new RuntimeException("You haven't purchased this product");
        }

        // Lấy các SOURCE file của product
        List<FileEntity> sourceFiles = fileStorageService.getSourceFilesByProduct(productId);

        // Tạo presigned URLs
        List<DownloadUrlResponse> responses = sourceFiles.stream()
                .filter(file -> FileSecurityStatus.CLEAN.name().equals(file.getSecurityStatus()))
                .filter(file -> file.getStatus() == FileStatus.ACTIVE)
                .map(file -> DownloadUrlResponse.builder()
                        .fileId(file.getUuid())
                        .filename(file.getOriginalFilename())
                        .downloadUrl(fileStorageService.getSecureDownloadUrl(file.getUuid(), userId))
                        .fileSize(file.getFileSize())
                        .contentType(file.getContentType())
                        .build())
                .collect(Collectors.toList());

        return ResponseEntity.ok(responses);
    }
}

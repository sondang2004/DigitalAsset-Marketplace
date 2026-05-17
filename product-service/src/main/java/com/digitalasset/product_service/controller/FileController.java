package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.FileResponse;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.exception.ErrorCode;
import com.digitalasset.product_service.service.FileStorageService;
import com.digitalasset.product_service.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/seller/products")
@RequiredArgsConstructor
@Tag(name = "Product File API", description = "Manage files of a product")
public class FileController {

    private final FileStorageService fileStorageService;
    private final ProductService productService;

    @PostMapping(value = "/{productId}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload new file for product (does NOT delete old files)")
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<ApiResponse<FileResponse>> uploadFile(
                    @PathVariable UUID productId,
                    @RequestParam("file") MultipartFile file,
                    @RequestParam(defaultValue = "PREVIEW") String fileType) {
            FileEntity saved = fileStorageService.uploadAndProcessFile(productId, file, fileType);
            return ResponseEntity.ok(ApiResponse.<FileResponse>builder()
                            .code(HttpStatus.OK.value())
                            .message("Success")
                            .result(FileResponse.fromEntity(saved))
                            .build());
    }

    @PostMapping(value = "/{productId}/source", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload SOURCE file (original, for buyers only)")
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<ApiResponse<FileResponse>> uploadSourceFile(
            @PathVariable UUID productId,
            @RequestParam("file") MultipartFile file) {
        FileEntity saved = fileStorageService.uploadAndProcessFile(productId, file, "SOURCE");
        return ResponseEntity.ok(ApiResponse.<FileResponse>builder()
                        .code(HttpStatus.OK.value())
                        .message("Success")
                        .result(FileResponse.fromEntity(saved))
                        .build());
    }

    @GetMapping("/{productId}/files")
    @Operation(summary = "Get all files of a product")
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<ApiResponse<List<FileResponse>>> getProductFiles(
                    @PathVariable UUID productId) {
        List<FileEntity> files = fileStorageService.getFilesByProduct(productId);
        List<FileResponse> response = files.stream()
                .map(FileResponse::fromEntity)
                .toList();
            return ResponseEntity.ok(ApiResponse.<List<FileResponse>>builder()
                            .code(HttpStatus.OK.value())
                            .message("Success")
                            .result(response)
                            .build());
    }

    @PutMapping(value = "/files/{uuid}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Replace existing file")
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<ApiResponse<FileResponse>> updateFile(
                    @PathVariable UUID uuid,
                    @RequestParam("file") MultipartFile file) {
            FileEntity updated = fileStorageService.updateFile(uuid, file);
            return ResponseEntity.ok(ApiResponse.<FileResponse>builder()
                            .code(HttpStatus.OK.value())
                            .message("Success")
                            .result(FileResponse.fromEntity(updated))
                            .build());
    }

    @GetMapping("/files/{uuid}/download")
    @Operation(summary = "Get a secure presigned download URL for a file")
    @PreAuthorize("hasAnyRole('BUYER', 'SELLER', 'ADMIN')")
    public ResponseEntity<ApiResponse<String>> getFileDownloadUrl(
            @PathVariable UUID uuid,
            @AuthenticationPrincipal Jwt jwt) {

        String userId = jwt.getSubject();
        log.info("Download request for file: {}, userId: {}", uuid, userId);

        FileEntity file = fileStorageService.getFile(uuid);

        // Kiểm tra quyền sở hữu (nếu là BUYER)
        boolean hasAccess = false;

        // Nếu là SELLER hoặc ADMIN thì luôn được truy cập
        List<String> roles = jwt.getClaimAsStringList("realm_access.roles");
        if (roles != null && (roles.contains("SELLER") || roles.contains("ADMIN"))) {
            hasAccess = true;
        } else {
            // BUYER phải kiểm tra đã mua sản phẩm chưa
            hasAccess = productService.hasUserPurchasedProduct(file.getProduct().getId(), userId);
        }

        if (!hasAccess) {
            log.warn("Access denied for user {} to file {}", userId, uuid);
            throw new AppException(ErrorCode.ACCESS_DENIED);
        }

        String downloadUrl = fileStorageService.getSecureDownloadUrl(uuid, userId);
        log.info("Generated download URL for file: {}", uuid);

        return ResponseEntity.ok(ApiResponse.<String>builder()
                .code(HttpStatus.OK.value())
                .message("Success")
                .result(downloadUrl)
                .build());
    }

    @DeleteMapping("/files/{uuid}")
    @Operation(summary = "Delete a file by UUID")
    @PreAuthorize("hasRole('SELLER')")
    public ResponseEntity<ApiResponse<Void>> deleteFile(@PathVariable UUID uuid) {
        log.info("Deleting file: {}", uuid);
        fileStorageService.deleteFile(uuid);
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("File deleted successfully")
                .build());
    }

}
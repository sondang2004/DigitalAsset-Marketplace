package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/seller/products")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SELLER')")
@Tag(name = "Product File API", description = "Manage files of a product")
public class FileController {

        private final FileStorageService fileStorageService;

        @PostMapping(value = "/{productId}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        @Operation(summary = "Upload new file for product (does NOT delete old files)")
        public ResponseEntity<FileEntity> uploadFile(
                        @PathVariable UUID productId,
                        @RequestParam("file") MultipartFile file,
                        @RequestParam(defaultValue = "PREVIEW") String fileType) {
                return ResponseEntity.ok(
                                fileStorageService.uploadAndProcessFile(productId, file, fileType));
        }

        /*
         */
        @GetMapping("/{productId}/files")
        @Operation(summary = "Get all files of a product")
        public ResponseEntity<List<FileEntity>> getProductFiles(
                        @PathVariable UUID productId) {
                return ResponseEntity.ok(
                                fileStorageService.getFilesByProduct(productId));
        }

        /**
         * Update file (replace)
         * → delete old storage
         * → upload new
         * → keep same UUID
         */
        @PutMapping(value = "/files/{uuid}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        @Operation(summary = "Replace existing file")
        public ResponseEntity<FileEntity> updateFile(
                        @PathVariable UUID uuid,
                        @RequestParam("file") MultipartFile file) {
                return ResponseEntity.ok(fileStorageService.updateFile(uuid, file));
        }

        @GetMapping("/files/{uuid}/download")
        @Operation(summary = "Get a secure presigned download URL for a file")
        public ResponseEntity<String> getFileDownloadUrl(
                        @PathVariable UUID uuid) {
                String downloadUrl = fileStorageService.getSecureDownloadUrl(uuid);
                return ResponseEntity.ok(downloadUrl);
        }
}
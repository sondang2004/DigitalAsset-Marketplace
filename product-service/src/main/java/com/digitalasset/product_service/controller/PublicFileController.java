package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.PublicFileResponse;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.repository.FileRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/public/products")
@RequiredArgsConstructor
@Tag(name = "Public Product API", description = "Public operations for browsing and searching products")
public class PublicFileController {
    private final FileRepository fileRepository;

    @Value("${minio.external-url:http://localhost:9000}")
    private String minioExternalUrl;

    @GetMapping("/{productId}/preview")
    @Operation(summary = "Get public preview files (no authentication required)")
    public ResponseEntity<List<PublicFileResponse>> getPublicPreviewFiles(@PathVariable UUID productId) {

        log.info("📸 Fetching public preview files for product: {}", productId);

        List<FileEntity> cleanFiles = fileRepository.findByProductIdAndFileTypeAndSecurityStatusAndStatus(
                productId,
                "PREVIEW",
                FileSecurityStatus.CLEAN.name(),
                FileStatus.ACTIVE
        );

        if (!cleanFiles.isEmpty()) {
            List<PublicFileResponse> response = cleanFiles.stream()
                    .map(file -> PublicFileResponse.fromEntity(file, minioExternalUrl))
                    .collect(Collectors.toList());
            log.info("✅ Found {} CLEAN preview files", response.size());
            return ResponseEntity.ok(response);
        }

        List<FileEntity> scanningFiles = fileRepository.findByProductIdAndFileTypeAndStatus(
                        productId,
                        "PREVIEW",
                        FileStatus.ACTIVE
                ).stream()
                .filter(f -> FileSecurityStatus.SCANNING.name().equals(f.getSecurityStatus()))
                .collect(Collectors.toList());

        if (!scanningFiles.isEmpty()) {
            log.info("⏳ Product {} has {} files still SCANNING", productId, scanningFiles.size());
            List<PublicFileResponse> response = scanningFiles.stream()
                    .map(file -> PublicFileResponse.fromEntity(file, minioExternalUrl))
                    .collect(Collectors.toList());
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
        }

        log.warn("⚠️ No preview files found for product: {}", productId);
        return ResponseEntity.ok(List.of());
    }
}

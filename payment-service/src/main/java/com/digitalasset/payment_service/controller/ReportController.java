package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.client.ProductServiceClient;
import com.digitalasset.payment_service.domain.entity.Report;
import com.digitalasset.payment_service.domain.enums.ReportStatus;
import com.digitalasset.payment_service.dto.request.CreateReportRequest;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.repository.ReportRepository;
import com.digitalasset.payment_service.service.FileStorageService;
import com.digitalasset.payment_service.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reportService;
    private final ReportRepository reportRepository;
    private final FileStorageService fileStorageService;
    private final ProductServiceClient productServiceClient;

    @PostMapping
    public ApiResponse<Void> createReport(@AuthenticationPrincipal Jwt jwt,
                                          @Valid @RequestBody CreateReportRequest request) {
        String userId = jwt.getSubject();
        String userEmail = jwt.getClaim("email");
        reportService.createReport(userId, userEmail, request);
        return ApiResponse.success(null);
    }

    @PostMapping(value = "/leak", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('SELLER')")
    public ApiResponse<Void> reportLeak(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam("productId") UUID productId,
            @RequestParam("file") MultipartFile file,
            @RequestParam("description") String description) throws IOException {

        try {
            String userId = jwt.getSubject();
            String userEmail = jwt.getClaim("email");
            String productName = null;

            try {
                var productResp = productServiceClient.getProduct(productId);
                if (productResp != null && productResp.getCode() == 200 && productResp.getResult() != null) {
                    productName = productResp.getResult().getTitle();
                }
            } catch (Exception e) {
                log.warn("Cannot fetch product name for productId: {}", productId, e);
            }
            if (productName == null) {
                productName = "Unknown Product";
            }

            UUID tempId = UUID.randomUUID();
            String fileUrl = fileStorageService.storeEvidenceFile(file, tempId); // dùng bean đã inject

            Report report = Report.builder()
                    .type("LEAK")
                    .productId(productId)
                    .productName(productName)
                    .reason(description)
                    .reporterUserId(userId)
                    .reporterEmail(userEmail)
                    .status(ReportStatus.PENDING)
                    .evidenceFileUrl(fileUrl)
                    .build();

            reportRepository.save(report);
            return ApiResponse.success(null);
        } catch (Exception e) {
            log.error("Error in reportLeak", e);
            throw e;
        }
    }

    @GetMapping("/{id}/evidence")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Resource> getEvidence(@PathVariable UUID id) throws IOException {
        Report report = reportRepository.findById(id).orElseThrow();
        if (report.getEvidenceFileUrl() == null) {
            return ResponseEntity.notFound().build();
        }
        Path filePath = Paths.get(report.getEvidenceFileUrl());
        Resource resource = new UrlResource(filePath.toUri());
        if (!resource.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + resource.getFilename() + "\"")
                .body(resource);
    }
}

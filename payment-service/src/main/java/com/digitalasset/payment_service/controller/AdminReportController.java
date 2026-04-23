package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.AdminReportResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/reports")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminReportController {
    private final ReportService reportService;

    @GetMapping
    public ApiResponse<Page<AdminReportResponse>> getReports(@PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.success(reportService.getAllPendingReports(pageable));
    }

    @PatchMapping("/{id}/resolve")
    public ApiResponse<Void> resolveReport(@PathVariable UUID id,
                                           @AuthenticationPrincipal Jwt jwt,
                                           @RequestParam(required = false) String resolutionNote) {
        String adminId = jwt.getSubject();
        reportService.resolveReport(id, adminId, resolutionNote);
        return ApiResponse.success(null);
    }
}

package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.request.CreateReportRequest;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reportService;

    @PostMapping
    public ApiResponse<Void> createReport(@AuthenticationPrincipal Jwt jwt,
                                          @Valid @RequestBody CreateReportRequest request) {
        String userId = jwt.getSubject();
        String userEmail = jwt.getClaim("email");
        reportService.createReport(userId, userEmail, request);
        return ApiResponse.success(null);
    }
}

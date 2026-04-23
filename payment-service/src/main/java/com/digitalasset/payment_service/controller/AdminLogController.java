package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.AdminLogResponse;
import com.digitalasset.payment_service.dto.response.AdminLogsSummary;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.service.SecurityLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/logs")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminLogController {
    private final SecurityLogService securityLogService;

    @GetMapping
    public ApiResponse<Page<AdminLogResponse>> getLogs(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String user,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String risk,
            @PageableDefault(size = 20) Pageable pageable) {
        Page<AdminLogResponse> logs = securityLogService.getLogs(from, to, user, type, risk, pageable);
        return ApiResponse.success(logs);
    }

    @GetMapping("/summary")
    public ApiResponse<AdminLogsSummary> getSummary() {
        return ApiResponse.success(securityLogService.getSummary());
    }
}

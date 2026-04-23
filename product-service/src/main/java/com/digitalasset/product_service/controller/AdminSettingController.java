package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.request.PlatformSettingsRequest;
import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.PlatformSettingsResponse;
import com.digitalasset.product_service.service.PlatformSettingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/settings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminSettingController {
    private final PlatformSettingService platformSettingService;

    @GetMapping
    public ApiResponse<PlatformSettingsResponse> getSettings() {
        return ApiResponse.success(platformSettingService.getSettings());
    }

    @PutMapping
    public ApiResponse<Void> updateSettings(@Valid @RequestBody PlatformSettingsRequest request) {
        platformSettingService.updateSettings(request);
        return ApiResponse.success(null);
    }
}

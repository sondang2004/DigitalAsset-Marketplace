package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.PlatformSettingsResponse;
import com.digitalasset.product_service.service.PlatformSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/internal")
@RequiredArgsConstructor
public class InternalSettingsController {
    private final PlatformSettingService platformSettingService;

    @GetMapping("/settings")
    public PlatformSettingsResponse getSettings() {
        return platformSettingService.getSettings();
    }
}

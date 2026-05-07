package com.digitalasset.payment_service.client;

import com.digitalasset.payment_service.dto.response.PlatformSettingsResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "internal-product-settings", url = "${product-service.url}")
public interface InternalProductSettingsClient {

    @GetMapping("/api/v1/internal/settings")
    PlatformSettingsResponse getPlatformSettings();
}
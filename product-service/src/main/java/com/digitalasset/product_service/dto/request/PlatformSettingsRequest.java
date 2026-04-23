package com.digitalasset.product_service.dto.request;

import lombok.Data;

import java.util.List;

@Data
public class PlatformSettingsRequest {
    private Integer commission;
    private Integer maxUploadSize;
    private List<String> allowedTypes;
}

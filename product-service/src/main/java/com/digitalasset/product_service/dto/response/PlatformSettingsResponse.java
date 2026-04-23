package com.digitalasset.product_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class PlatformSettingsResponse {
    private Integer commission;
    private Integer maxUploadSize;
    private List<String> allowedTypes;
}

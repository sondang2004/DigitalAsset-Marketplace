package com.digitalasset.payment_service.dto.response;

import lombok.Data;
import java.util.List;

@Data
public class PlatformSettingsResponse {
    private Integer commission;
    private Integer maxUploadSize;
    private List<String> allowedTypes;
}
package com.digitalasset.download_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LicenseValidationResponse {
    private boolean valid;
    private UUID licenseId;
    private int maxDownloads;
    private int currentDownloads;
    private String status;
}

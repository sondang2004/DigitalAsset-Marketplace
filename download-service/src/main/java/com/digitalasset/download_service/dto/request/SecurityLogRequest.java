package com.digitalasset.download_service.dto.request;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class SecurityLogRequest {
    private String userId;
    private String userEmail;
    private String action;
    private UUID productId;
    private String productName;
    private String ipAddress;
    private String deviceFingerprint;
    private Double riskScore;
    private String status;
    private String reason;
    private UUID licenseId;
}

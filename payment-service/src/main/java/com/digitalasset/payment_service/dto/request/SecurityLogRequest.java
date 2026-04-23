package com.digitalasset.payment_service.dto.request;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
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

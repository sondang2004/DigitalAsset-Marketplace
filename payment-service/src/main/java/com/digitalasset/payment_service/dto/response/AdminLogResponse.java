package com.digitalasset.payment_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AdminLogResponse {
    private UUID id;
    private String user;
    private String userId;
    private String action;
    private String product;
    private UUID productId;
    private String ip;
    private String device;
    private Double riskScore;
    private String status;
    private String reason;
    private UUID licenseId;
    private LocalDateTime timestamp;
}

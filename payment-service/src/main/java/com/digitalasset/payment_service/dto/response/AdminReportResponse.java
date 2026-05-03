package com.digitalasset.payment_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AdminReportResponse {
    private UUID id;
    private String type;
    private String targetUserId;
    private String targetUser;
    private UUID productId;
    private String product;
    private String evidenceFileUrl;
    private String reason;
    private String reporterInfo;
    private String status;
    private LocalDateTime createdAt;
}

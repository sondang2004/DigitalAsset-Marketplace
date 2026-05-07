package com.digitalasset.payment_service.dto.response;

import com.digitalasset.payment_service.domain.enums.RefundStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class RefundRequestResponse {
    private UUID id;
    private UUID orderId;
    private String userId;
    private String userEmail;
    private String userName;
    private BigDecimal orderAmount;
    private String reason;
    private RefundStatus status;
    private LocalDateTime requestedAt;
    private String resolutionNote;
    private String resolvedBy;
}

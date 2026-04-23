package com.digitalasset.payment_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.UUID;

@Data
public class CreateReportRequest {
    @NotBlank
    private String type; // COPYRIGHT, SPAM, FRAUD, ABUSE, OTHER
    private String targetUserId;
    private UUID productId;
    @NotBlank
    private String reason;
}

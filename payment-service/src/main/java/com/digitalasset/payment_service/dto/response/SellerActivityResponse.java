package com.digitalasset.payment_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SellerActivityResponse {
    private UUID id;
    private String type;           // ORDER, PRODUCT_APPROVED, REVIEW, WITHDRAWAL
    private String title;
    private String description;
    private BigDecimal amount;
    private String status;
    private String referenceId;
    private LocalDateTime createdAt;
}

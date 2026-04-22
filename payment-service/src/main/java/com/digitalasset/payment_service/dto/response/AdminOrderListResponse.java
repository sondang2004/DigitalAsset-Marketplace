package com.digitalasset.payment_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AdminOrderListResponse {
    private UUID id;
    private String userId;
    private String userEmail;
    private String userName;
    private String productName;
    private BigDecimal totalAmount;
    private String status;
    private LocalDateTime createdAt;
}

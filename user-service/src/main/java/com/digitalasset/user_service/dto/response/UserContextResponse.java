package com.digitalasset.user_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class UserContextResponse {
    private boolean allowed;
    private String role;
    private Double riskScore;
    private String reason;
}

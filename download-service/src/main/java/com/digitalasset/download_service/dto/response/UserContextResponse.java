package com.digitalasset.download_service.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserContextResponse {
    private boolean allowed;
    private String role;
    private double riskScore;
    private String reason;
}

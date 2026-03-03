package com.digitalasset.user_service.dto.response;

import com.digitalasset.user_service.entity.SellerRequest;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class BecomeSellerResponse {
    private UUID id;
    private String userId;
    private String userName;
    private String email;
    private String reason;
    private String status;
    private LocalDateTime createdAt;
    private String rejectionReason;

    public static BecomeSellerResponse fromEntity(SellerRequest request) {
        return BecomeSellerResponse.builder()
                .id(request.getId())
                .userId(request.getUserId())
                .userName(request.getUsername())
                .email(request.getEmail())
                .reason(request.getReason())
                .status(request.getStatus().name())
                .createdAt(request.getCreatedAt())
                .rejectionReason(request.getRejectionReason())
                .build();
    }
}

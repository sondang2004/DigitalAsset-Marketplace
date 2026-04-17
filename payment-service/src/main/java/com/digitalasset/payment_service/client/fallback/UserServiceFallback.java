package com.digitalasset.payment_service.client.fallback;

import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
public class UserServiceFallback implements UserServiceClient {
    @Override
    public ApiResponse<UserInfoResponse> getUserInfo(UUID userId) {
        log.warn("User service is unavailable for user: {}", userId);
        return ApiResponse.<UserInfoResponse>builder()
                .code(503)
                .message("User service unavailable")
                .result(null)
                .build();
    }
}

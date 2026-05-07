package com.digitalasset.payment_service.client;

import com.digitalasset.payment_service.client.fallback.UserServiceFallback;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "user-service", url = "${user-service.url}", fallback = UserServiceFallback.class,
        configuration = com.digitalasset.payment_service.config.FeignAuthInterceptor.class)
public interface UserServiceClient {
    @GetMapping("/api/v1/users/{userId}")
    ApiResponse<UserInfoResponse>  getUserInfo(@PathVariable("userId") UUID userId);
}

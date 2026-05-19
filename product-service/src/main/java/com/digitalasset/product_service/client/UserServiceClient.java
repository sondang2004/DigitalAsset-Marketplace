package com.digitalasset.product_service.client;

import com.digitalasset.product_service.config.FeignAuthInterceptor;
import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.UserInfoResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "user-service", url = "${user-service.url}", configuration = FeignAuthInterceptor.class)
public interface UserServiceClient {
    @GetMapping("/api/v1/users/{userId}")
    ApiResponse<UserInfoResponse> getUserInfo(@PathVariable("userId") UUID userId);
}

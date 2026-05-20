package com.digitalasset.download_service.client;

import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.dto.response.UserInfoResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@FeignClient(name = "user-service", url = "${services.user.url}")
public interface UserServiceClient {

    @PutMapping("/internal/users/{userId}/suspend")
    void suspendUser(@PathVariable("userId") String userId,
                     @RequestBody Map<String, String> payload,
                     @RequestHeader("X-Internal-API-Key") String apiKey);

    @GetMapping("/api/v1/users/{userId}")
    ApiResponse<UserInfoResponse> getUserInfo(@PathVariable("userId") UUID userId);
}
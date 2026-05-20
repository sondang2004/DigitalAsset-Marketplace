package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.service.AdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class InternalUserController {
    private final AdminService adminService;

    @Value("${internal.api.key}")
    private String internalApiKey;

    @PutMapping("/users/{userId}/suspend")
    public ApiResponse<Void> suspendUserInternal(
            @PathVariable String userId,
            @RequestBody(required = false) Map<String, String> payload,
            @RequestHeader(value = "X-Internal-API-Key", required = false) String apiKey) {

        // Kiểm tra API key
        if (apiKey == null || !apiKey.equals(internalApiKey)) {
            log.warn("Invalid or missing API key for internal suspend request");
            return ApiResponse.<Void>builder()
                    .code(HttpStatus.UNAUTHORIZED.value())
                    .message("Unauthorized")
                    .build();
        }

        log.info("Internal request to suspend user: {}", userId);

        String reason = payload != null ? payload.getOrDefault("reason", "Suspended by system") : "Suspended by system";
        String adminId = "system";

        adminService.suspendUser(adminId, userId, reason);

        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("User suspended successfully")
                .build();
    }

    @DeleteMapping("/users/{userId}/suspend")
    public ApiResponse<Void> liftSuspensionInternal(
            @PathVariable String userId,
            @RequestBody(required = false) Map<String, String> payload,
            @RequestHeader(value = "X-Internal-API-Key", required = false) String apiKey) {

        if (apiKey == null || !apiKey.equals(internalApiKey)) {
            log.warn("Invalid or missing API key for internal lift request");
            return ApiResponse.<Void>builder()
                    .code(HttpStatus.UNAUTHORIZED.value())
                    .message("Unauthorized")
                    .build();
        }

        log.info("Internal request to lift suspension for user: {}", userId);

        String reason = payload != null ? payload.getOrDefault("reason", "Lifted by system") : "Lifted by system";
        String adminId = "system";

        adminService.liftSuspension(adminId, userId, reason);

        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Suspension lifted successfully")
                .build();
    }
}
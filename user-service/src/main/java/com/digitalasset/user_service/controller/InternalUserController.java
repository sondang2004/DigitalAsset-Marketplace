package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.service.AdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class InternalUserController {
    private final AdminService adminService;

    @PutMapping("/users/{userId}/suspend")
    public ApiResponse<Void> suspendUserInternal(
            @PathVariable String userId,
            @RequestBody(required = false) Map<String, String> payload) {

        log.info("Internal request to suspend user: {}", userId);

        String reason = payload != null ? payload.getOrDefault("reason", "Suspended by system") : "Suspended by system";
        String adminId = "system";  // Internal calls use system admin

        adminService.suspendUser(adminId, userId, reason);

        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("User suspended successfully")
                .build();
    }

    @DeleteMapping("/users/{userId}/suspend")
    public ApiResponse<Void> liftSuspensionInternal(
            @PathVariable String userId,
            @RequestBody(required = false) Map<String, String> payload) {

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

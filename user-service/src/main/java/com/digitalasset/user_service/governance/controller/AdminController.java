package com.digitalasset.user_service.governance.controller;

import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.governance.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/users")
public class AdminController {

    private final AdminService adminService;

    @PostMapping("/suspensions")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<Void> suspendUser(@AuthenticationPrincipal Jwt jwt, @RequestBody Map<String, String> payload) {
        String adminId = jwt.getSubject();
        String targetUserId = payload.get("userId");
        String reason = payload.getOrDefault("reason", "No reason provided");
        
        adminService.suspendUser(adminId, targetUserId, reason);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("User suspended successfully")
                .build();
    }

    @DeleteMapping("/suspensions")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<Void> liftSuspension(@AuthenticationPrincipal Jwt jwt, @RequestBody Map<String, String> payload) {
        String adminId = jwt.getSubject();
        String targetUserId = payload.get("userId");
        String reason = payload.getOrDefault("reason", "No reason provided");
        
        adminService.liftSuspension(adminId, targetUserId, reason);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("User suspension lifted successfully")
                .build();
    }

    @PostMapping("/{userId}/approve-seller")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ApiResponse<Void> approveSeller(@AuthenticationPrincipal Jwt jwt, @PathVariable String userId) {
        String adminId = jwt.getSubject();
        adminService.approveSeller(adminId, userId);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Seller approved successfully")
                .build();
    }
}

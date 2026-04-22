package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.request.ChangeRoleRequest;
import com.digitalasset.user_service.dto.response.AdminUserResponse;
import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.dto.response.BecomeSellerResponse;
import com.digitalasset.user_service.service.AdminService;
import com.digitalasset.user_service.service.SellerRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/users")
public class AdminController {

    private final AdminService adminService;

    @PostMapping("/suspensions")
    @PreAuthorize("hasAuthority('ADMIN')")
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
    @PreAuthorize("hasAuthority('ADMIN')")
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
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<Void> approveSeller(@AuthenticationPrincipal Jwt jwt, @PathVariable String userId) {
        String adminId = jwt.getSubject();
        adminService.approveSeller(adminId, userId);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Seller approved successfully")
                .build();
    }
    private final SellerRequestService sellerRequestService;
    @GetMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<List<BecomeSellerResponse>> getPendingRequests() {
        return ApiResponse.<List<BecomeSellerResponse>>builder()
                .code(HttpStatus.OK.value())
                .message("Pending requests retrieved")
                .result((sellerRequestService.getPendingRequests()))
                .build();
    }

    @PostMapping("/{requestId}/approve")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<Void> approveRequest(@PathVariable UUID requestId, @AuthenticationPrincipal Jwt adminJwt) {
        String adminId = adminJwt.getSubject();
        sellerRequestService.approveRequest(requestId, adminId);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Request approved, user is now a seller")
                .build();
    }

    @PostMapping("/{requestId}/reject")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<Void> rejectRequest(@PathVariable UUID requestId,
                                           @AuthenticationPrincipal Jwt jwt,
                                           @RequestParam String reason) {
        String adminId = jwt.getSubject();
        sellerRequestService.rejectRequest(requestId, adminId, reason);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Request rejected")
                .build();
    }
    @PatchMapping("/{userId}/role")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<Void> changeUserRole(@AuthenticationPrincipal Jwt jwt,
                                            @PathVariable String userId,
                                            @Valid @RequestBody ChangeRoleRequest request) {
        String adminId = jwt.getSubject();
        adminService.changeUserRole(adminId, userId, request.getRole());
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Role updated successfully")
                .build();
    }

    @DeleteMapping("/{userId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<Void> deleteUser(@AuthenticationPrincipal Jwt jwt,
                                        @PathVariable String userId) {
        String adminId = jwt.getSubject();
        adminService.deleteUser(adminId, userId);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("User disabled successfully")
                .build();
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<AdminUserResponse> getUserById(@PathVariable String userId) {
        AdminUserResponse user = adminService.getUserByIdForAdmin(userId);
        return ApiResponse.<AdminUserResponse>builder()
                .code(HttpStatus.OK.value())
                .message("User retrieved successfully")
                .result(user)
                .build();
    }
}

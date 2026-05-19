package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.entity.UserDevice;
import com.digitalasset.user_service.service.DeviceService;
import com.digitalasset.user_service.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users/me/devices")
public class DeviceController {

    private final DeviceService deviceService;
    private final UserService userService;

    @GetMapping
    public ApiResponse<List<UserDevice>> getMyDevices(@AuthenticationPrincipal Jwt jwt) {
        var userId = jwt.getSubject();
        userService.checkNotSuspended(userId);
        return ApiResponse.<List<UserDevice>>builder()
                .code(HttpStatus.OK.value())
                .message("Fetched devices successfully")
                .result(deviceService.getUserDevices(userId))
                .build();
    }

    @DeleteMapping("/{hash}")
    public ApiResponse<Void> removeDevice(@AuthenticationPrincipal Jwt jwt, @PathVariable("hash") String deviceHash) {
        var userId = jwt.getSubject();
        userService.checkNotSuspended(userId);
        deviceService.deleteDevice(userId, deviceHash);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Device removed successfully")
                .build();
    }

    @PatchMapping("/{hash}/trust")
    public ApiResponse<Void> updateDeviceTrust(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("hash") String deviceHash,
            @RequestBody Map<String, String> payload) {
        
        var userId = jwt.getSubject();
        userService.checkNotSuspended(userId);
        String status = payload.get("status");
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("Status cannot be empty");
        }
        
        deviceService.updateDeviceTrust(userId, deviceHash, status);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Device trust updated successfully")
                .build();
    }
}

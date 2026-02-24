package com.digitalasset.user_service.identity.controller;

import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.identity.entity.User;
import com.digitalasset.user_service.identity.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    @PostMapping
    ApiResponse<Void> registration(@RequestBody CreateUserRequest request) {
        userService.registerUser(request);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.CREATED.value())
                .message("Profile created successfully")
                .build();
    }

    @GetMapping("/me")
    ApiResponse<User> getMyProfile(@AuthenticationPrincipal Jwt jwt) {
        var userId = jwt.getSubject();
        return ApiResponse.<User>builder()
                .code(HttpStatus.OK.value())
                .message("Fetched profile successfully")
                .result(userService.getUserById(userId))
                .build();
    }

    @PutMapping("/me")
    ApiResponse<UpdateUserResponse> updateProfile(@AuthenticationPrincipal Jwt jwt, @RequestBody UpdateUserRequest request) {
        var userId = jwt.getSubject();
        var result = userService.updateUser(userId, request);
        return ApiResponse.<UpdateUserResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Profile updated successfully")
                .result(result)
                .build();
    }

    @PostMapping("/me/seller-request")
    ApiResponse<Void> requestSeller(@AuthenticationPrincipal Jwt jwt) {
        var userId = jwt.getSubject();
        userService.requestSeller(userId);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Seller request submitted successfully")
                .build();
    }
}

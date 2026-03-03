package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.request.*;
import com.digitalasset.user_service.entity.SellerRequest;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.service.UserService;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService UserService;

    @PostMapping
    public ApiResponse<Void> registerUser(@RequestBody CreateUserRequest request) {
        UserService.registerUser(request);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.CREATED.value())
                .message("Profile created successfully")
                .build();
    }

    @GetMapping("/me")
    public ApiResponse<User> getMyProfile(@AuthenticationPrincipal Jwt jwt) {
        var userId = jwt.getSubject();
        return ApiResponse.<User>builder()
                .code(HttpStatus.OK.value())
                .message("Profile retrieved successfully")
                .result(UserService.getUserById(userId, jwt))
                .build();
    }

    @PostMapping("/me/seller-request")
    public ApiResponse<Void> requestSellerStatus(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BecomeSellerRequest becomeSellerRequest) {
        var userId = jwt.getSubject();
        String username = jwt.getClaim("preferred_username");
        String email = jwt.getClaim("email");
        UserService.requestSellerStatus(userId, username, email, becomeSellerRequest.getReason());
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Seller status requested successfully")
                .build();
    }

    @GetMapping("/all")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<List<User>> getAllProfiles() {
        return ApiResponse.<List<User>>builder()
                .code(HttpStatus.OK.value())
                .message("Get all profiles successfully")
                .result(UserService.getAllProfiles())
                .build();
    }

    @PutMapping("/me")
    public ApiResponse<UpdateUserResponse> updateProfile(@AuthenticationPrincipal Jwt jwt, @RequestBody UpdateUserRequest request) {

        var userId = jwt.getSubject();
        var result = UserService.updateUser(userId, request);
        return ApiResponse.<UpdateUserResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Profile updated successfully")
                .result(result)
                .build();
    }

}

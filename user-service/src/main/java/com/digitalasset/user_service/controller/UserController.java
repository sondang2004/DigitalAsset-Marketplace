package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.request.*;
import com.digitalasset.user_service.dto.response.*;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    @PostMapping
    public ApiResponse<Void> registerUser(@RequestBody CreateUserRequest request) {
        userService.registerUser(request);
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
                .result(userService.getUserById(userId, jwt))
                .build();
    }

    @PostMapping("/me/seller-request")
    public ApiResponse<Void> requestSellerStatus(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BecomeSellerRequest becomeSellerRequest) {
        var userId = jwt.getSubject();
        String username = jwt.getClaim("preferred_username");
        String email = jwt.getClaim("email");
        userService.requestSellerStatus(userId, username, email, becomeSellerRequest.getReason());
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Seller status requested successfully")
                .build();
    }

    @GetMapping("/all")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<Page<AdminUserResponse>> getAllUsers(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<User> userPage = userService.getAllUsers(search, pageable);
        Page<AdminUserResponse> responsePage = userPage.map(this::convertToAdminUserResponse);

        return ApiResponse.<Page<AdminUserResponse>>builder()
                .code(HttpStatus.OK.value())
                .message("Success")
                .result(responsePage)
                .build();
    }

    // Helper method chuyển đổi User -> AdminUserResponse
    private AdminUserResponse convertToAdminUserResponse(User user) {
        return AdminUserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .username(user.getUsername())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .avatar(user.getAvatar())
                .status(user.getStatus() != null ? user.getStatus().name() : "ACTIVE")
                .role(user.getRole() != null ? user.getRole().name() : "BUYER")
                .createdAt(user.getCreatedAt())
                .build();
    }

    @PutMapping("/me")
    public ApiResponse<UpdateUserResponse> updateProfile(@AuthenticationPrincipal Jwt jwt, @RequestBody UpdateUserRequest request) {

        var userId = jwt.getSubject();
        var result = userService.updateUser(userId, request);
        return ApiResponse.<UpdateUserResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Profile updated successfully")
                .result(result)
                .build();
    }

}

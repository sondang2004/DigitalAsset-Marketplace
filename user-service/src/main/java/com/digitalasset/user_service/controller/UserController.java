package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.request.*;
import com.digitalasset.user_service.dto.response.*;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import com.digitalasset.user_service.repository.UserRepository;
import com.digitalasset.user_service.service.FileStorageService;
import com.digitalasset.user_service.service.SellerRequestService;
import com.digitalasset.user_service.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;
    private final SellerRequestService sellerRequestService;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> registerUser(@RequestBody CreateUserRequest request) {
        userService.registerUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<Void>builder()
                        .code(HttpStatus.CREATED.value())
                        .message("Profile created successfully")
                        .build()
        );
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
        userService.checkNotSuspended(userId);
        String username = jwt.getClaim("preferred_username");
        String email = jwt.getClaim("email");
        userService.requestSellerStatus(userId, username, email, becomeSellerRequest);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Seller status requested successfully")
                .build();
    }

    @GetMapping("/all")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ApiResponse<Page<AdminUserResponse>> getAllUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<User> userPage = userService.getAllUsers(search, role, status, pageable);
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
                .phoneNumber(user.getPhoneNumber())
                .bio(user.getBio())
                .createdAt(user.getCreatedAt())
                .build();
    }

    @PutMapping("/me")
    public ApiResponse<UpdateUserResponse> updateProfile(@AuthenticationPrincipal Jwt jwt, @RequestBody UpdateUserRequest request) {

        var userId = jwt.getSubject();
        userService.checkNotSuspended(userId);
        var result = userService.updateUser(userId, request);
        return ApiResponse.<UpdateUserResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Profile updated successfully")
                .result(result)
                .build();
    }

    @GetMapping("/me/seller-request/pending")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Boolean> hasPendingSellerRequest(@AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        boolean hasPending = sellerRequestService.hasPendingRequest(userId);
        return ApiResponse.<Boolean>builder()
                .code(HttpStatus.OK.value())
                .message("Success")
                .result(hasPending)
                .build();
    }

    @PostMapping("/me/avatar")
    public ApiResponse<String> uploadAvatar(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam("file") MultipartFile file) {

        String userId = jwt.getSubject();
        userService.checkNotSuspended(userId);

        // Validate file
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.FILE_EMPTY);
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new AppException(ErrorCode.FILE_TOO_LARGE);
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new AppException(ErrorCode.INVALID_FILE_TYPE);
        }

        try {
            // Chuyển file thành base64
            String base64Avatar = fileStorageService.saveAvatarAsBase64(file);

            // Lấy user hiện tại và cập nhật avatar
            User existingUser = userService.getUserById(userId, jwt);
            existingUser.setAvatar(base64Avatar);
            userRepository.save(existingUser);

            return ApiResponse.<String>builder()
                    .code(HttpStatus.OK.value())
                    .message("Avatar uploaded successfully")
                    .result(base64Avatar)
                    .build();

        } catch (Exception e) {
            log.error("Failed to upload avatar for user: {}", userId, e);
            throw new AppException(ErrorCode.UPLOAD_FAILED);
        }
    }

    @DeleteMapping("/me/avatar")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> deleteAvatar(@AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        userService.checkNotSuspended(userId);
        User user = userService.getUserById(userId, jwt);
        user.setAvatar(null);
        userRepository.save(user);

        return ApiResponse.<Void>builder()
                .code(HttpStatus.OK.value())
                .message("Avatar deleted successfully")
                .build();
    }

    @GetMapping("/{userId}")
    @PreAuthorize("permitAll()")
    public ApiResponse<User> getUserById(@PathVariable String userId) {
        User user = userService.getUserBasicInfo(userId);
        return ApiResponse.<User>builder()
                .code(HttpStatus.OK.value())
                .message("User retrieved successfully")
                .result(user)
                .build();
    }

}

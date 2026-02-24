package com.digitalasset.user_service.controller;

<<<<<<< Updated upstream
import com.digitalasset.user_service.entity.User;
=======
import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.ApiResponse;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.service.UserService;
>>>>>>> Stashed changes
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/v1/profiles")
public class UserController {

    private final UserService UserService;

    @PostMapping
    ApiResponse<Void> registration(@RequestBody CreateUserRequest request) {
        UserService.registerUser(request);
        return ApiResponse.<Void>builder()
                .code(HttpStatus.CREATED.value())
                .message("Profile created successfully")
                .build();
    }

    @GetMapping("/users")
    ApiResponse<List<User>> getAllProfiles() {
        return ApiResponse.<List<User>>builder()
                .code(HttpStatus.OK.value())
                .message("Get all profiles successfully")
                .result(UserService.getAllProfiles())
                .build();
    }

    @PutMapping
    ApiResponse<UpdateUserResponse> updateProfile(@AuthenticationPrincipal Jwt jwt, @RequestBody UpdateUserRequest request) {

        var userId = jwt.getSubject();
        var result = UserService.updateUser(userId, request);
        return ApiResponse.<UpdateUserResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Profile updated successfully")
                .result(result)
                .build();
    }

}

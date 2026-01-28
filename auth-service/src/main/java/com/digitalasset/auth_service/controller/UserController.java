package com.digitalasset.auth_service.controller;

import com.digitalasset.auth_service.dto.UserDTO;
import com.digitalasset.auth_service.model.User;
import com.digitalasset.auth_service.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Users", description = "User management APIs")
public class UserController {
    private final UserService userService;

    @Operation(
            summary = "Get user by ID",
            description = "Retrieve user information by user ID"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User found"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/{id}")
    public ResponseEntity<?> getUserById(
            @Parameter(description = "User ID", required = true, example = "123e4567-e89b-12d3-a456-426614174000")
            @PathVariable String id){
        try {
            User user = userService.getUserById(id)
                    .orElseThrow(() -> new IllegalArgumentException("User not found with email: " + id));

            UserDTO userDTO =UserDTO.fromEntity(user);

            Map<String,Object> response = new HashMap<>();
            response.put("success",true);
            response.put("user",userDTO);

            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            Map<String,Object> errorResponse = new HashMap<>();
            errorResponse.put("success",false);
            errorResponse.put("message",e.getMessage());

            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
        }
    }

    @Operation(
            summary = "Get user by email",
            description = "Retrieve user information by user email"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User found"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/email/{email}")
    public ResponseEntity<?> getUserByEmail(
            @Parameter(description = "User email", required = true, example = "user@gmail.com")
            @PathVariable String email){
        try {
            User user = userService.getUserByEmail(email)
                    .orElseThrow(() -> new IllegalArgumentException("User not found with email: " + email));

            UserDTO userDTO =UserDTO.fromEntity(user);
            Map<String,Object> response = new HashMap<>();
            response.put("success",true);
            response.put("user",userDTO);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            Map<String,Object> errorResponse = new HashMap<>();
            errorResponse.put("success",false);
            errorResponse.put("message",e.getMessage());

            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);

        }
    }

    @Operation(
            summary = "Get user by name",
            description = "Retrieve user info by username"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User found"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/username/{username}")
    public ResponseEntity<?> getUserByUsername(
            @Parameter(description = "User name", required = true, example = "Jenny Bui")
            @PathVariable String username) {
        try {
            User user = userService.getUserByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("User not found with username: " + username));

            UserDTO userDTO = UserDTO.fromEntity(user);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("user", userDTO);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", e.getMessage());

            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
        }
    }

    @Operation(
            summary = "Get all users",
            description = "Retrieve all users (requires ADMIN role)"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Users retrieved"),
            @ApiResponse(responseCode = "404", description = "Access denied - ADMIN role required")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping
    public ResponseEntity<?> getAllUsers() {
        try {
            List<UserDTO> users = userService.getAllUsers().stream()
                    .map(UserDTO::fromEntity)
                    .collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("total", users.size());
            response.put("users", users);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error getting all users: {}", e.getMessage());

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", "Failed to get users");

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    @Operation(
            summary = "Update user",
            description = "Update user information"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User updated"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @PutMapping("/{id}")
    public ResponseEntity<?> updateUser(
            @Parameter(description = "User ID", required = true)
            @PathVariable String id,
            @Parameter(
                    description = "User updates",
                    required = true,
                    schema = @Schema(implementation = User.class)
            )
            @RequestBody User userUpdates) {
        try {
            User updatedUser = userService.updateUser(id, userUpdates);
            UserDTO userDTO = UserDTO.fromEntity(updatedUser);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "User updated successfully");
            response.put("user", userDTO);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", e.getMessage());

            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
        }
    }

    @Operation(
            summary = "Delete user",
            description = "Delete user"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User deleted"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(
            @Parameter(description = "User ID", required = true)
            @PathVariable String id) {
        try {
            userService.deleteUser(id);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "User deleted successfully");

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", e.getMessage());

            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
        }
    }

    @Operation(
            summary = "Check email availability",
            description = "Check if an email is available for registration"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Email check completed")
    })
    @GetMapping("/check-email/{email}")
    public ResponseEntity<?> checkEmail(
            @Parameter(description = "Email to check",  required = true, example = "user@example.com")
            @PathVariable String email) {
        boolean exists = userService.checkEmailExists(email);

        Map<String, Object> response = new HashMap<>();
        response.put("email", email);
        response.put("exists", exists);
        response.put("available", !exists);

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Check username exist",
            description = "Check if an username is exist"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Username exist"),
            @ApiResponse(responseCode = "400", description = "Username not exist")
    })
    @GetMapping("/check-username/{username}")
    public ResponseEntity<?> checkUsername(
            @Parameter(description = "Username to check", required = true)
            @PathVariable String username) {
        boolean exists = userService.checkUsernameExists(username);

        Map<String, Object> response = new HashMap<>();
        response.put("username", username);
        response.put("exists", exists);
        response.put("available", !exists);

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Service health check",
            description = "Check the health status of the auth service"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Service is healthy")
    })
    @GetMapping("/health")
    public ResponseEntity<?> healthCheck() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("service", "auth-service");
        health.put("timestamp", System.currentTimeMillis());
        health.put("version", "1.0.0");

        // Check database connection
        try {
            long userCount = userService.getAllUsers().size();
            health.put("database", "connected");
            health.put("user_count", userCount);
        } catch (Exception e) {
            health.put("database", "disconnected");
            health.put("error", e.getMessage());
        }

        return ResponseEntity.ok(health);
    }
}

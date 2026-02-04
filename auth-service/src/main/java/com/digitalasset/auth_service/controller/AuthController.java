package com.digitalasset.auth_service.controller;

import com.digitalasset.auth_service.dto.RegisterRequest;
import com.digitalasset.auth_service.dto.UserDTO;
import com.digitalasset.auth_service.model.User;
import com.digitalasset.auth_service.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Authentication", description = "Authentication APIs for user registration, login and token management")
public class AuthController {
    private final UserService userService;

    @Operation(
            summary = "Register new user",
            description = "Register a new user in both Keycloak and local database"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "User registered successfully",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = Map.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Bad request - validation errors",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = Map.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Conflict - user already exists",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = Map.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = Map.class)
                    )
            )
    })
    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Parameter(
                    description = "User registration request",
                    required = true,
                    schema = @Schema(implementation = RegisterRequest.class)
            )
            @Valid @RequestBody RegisterRequest request){
        try {
            User user = userService.registerUser(request);
            UserDTO userDTO = UserDTO.fromEntity(user);

            Map<String,Object> response = new HashMap<>();
            response.put("success",true);
            response.put("message", "User registered successfully");
            response.put("user", userDTO);
            response.put("note", "Please login with Keycloak using your credentials");
            response.put("login_url", "http://localhost:8081/realms/digital-asset/protocol/openid-connect/auth");

            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            log.error("Registration error: {}", e.getMessage());

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", e.getMessage());
            errorResponse.put("timestamp", System.currentTimeMillis());

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
        } catch (Exception e) {
            log.error("Unexpected registration error: {}", e.getMessage(), e);

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", "Registration failed. Please try again.");
            errorResponse.put("timestamp", System.currentTimeMillis());

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }

    @Operation(
            summary = "Sync user from keycloak",
            description = "Sync a user from keycloak to local database"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User synced successfully"),
            @ApiResponse(responseCode = "404", description = "User not found in keycloak")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping("/sync/{email}")
    public ResponseEntity<?> syncUser(
            @Parameter(
                    description = "User email",
                    required = true,
                    example = "user@example.com"
            )
            @PathVariable String email){
        try {
            User user = userService.syncUserFromKeycloak(email);
            UserDTO userDTO = UserDTO.fromEntity(user);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "User synced from Keycloak");
            response.put("user", userDTO);

            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            log.error("Sync error: {}", e.getMessage());

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", e.getMessage());

            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
        }
    }

    @Operation(
            summary = "Validate JWT token",
            description = "Validate a JWT token"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Token is valid"),
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/validate")
    public ResponseEntity<?> validateToken(
            @Parameter(description = "JWT token", required = true, example = "eyJhbGciOiJSUzI1NiIsInR5cCIgOiAiSldUIiwia2lkIiA6ICJ...")
            @RequestParam String token){
        Map<String,Object> response = new HashMap<>();
        response.put("valid", true);
        response.put("message", "Token validated successfully");
        response.put("timestamp", System.currentTimeMillis());

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Get current user info",
            description = "Get information of currently authenticated user"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User info retrieved"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        String email = jwt.getClaimAsString("email");

        User user = userService.getUserByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found with email: " + email
                        )
                );

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "user", UserDTO.fromEntity(user)
                )
        );
    }

    @Operation(
            summary = "Logout user",
            description = "Logout endpoint"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Logout instructions")
    })
    @SecurityRequirement(name = "Bearer Authentication")
    @PostMapping("/logout")
    public ResponseEntity<?> logout(){
        Map<String,Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Please clear your tokens on the frontend");
        response.put("note", "For complete logout, call Keycloak logout endpoint");
        response.put("logout_url", "http://localhost:8081/realms/digital-asset/protocol/openid-connect/logout");

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Get Keycloak configuration",
            description = "Get Keycloak OIDC configuration for frontend"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Keycloak info retrieved")
    })
    @GetMapping("/keycloak-info")
    public ResponseEntity<?> getKeycloakInfo() {
        Map<String, Object> info = new HashMap<>();
        info.put("issuer", "http://localhost:8081/realms/digital-asset");
        info.put("authorization_endpoint", "http://localhost:8081/realms/digital-asset/protocol/openid-connect/auth");
        info.put("token_endpoint", "http://localhost:8081/realms/digital-asset/protocol/openid-connect/token");
        info.put("userinfo_endpoint", "http://localhost:8081/realms/digital-asset/protocol/openid-connect/userinfo");
        info.put("client_id", "frontend-app");
        info.put("realm", "digital-asset");

        return ResponseEntity.ok(info);
    }
}

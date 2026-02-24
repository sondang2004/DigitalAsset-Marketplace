package com.digitalasset.auth_service.controller;

import com.digitalasset.auth_service.model.CreateUserRequest;
import com.digitalasset.auth_service.model.UpdateUserRequest;
import com.digitalasset.auth_service.service.KeycloakUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final KeycloakUserService keycloakUserService;

    // ===== READ: current user =====
    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        return jwt.getClaims();
    }

    // ===== CREATE =====
    @PostMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public UUID createUser(@RequestBody CreateUserRequest req) {
        UUID userId = keycloakUserService.createUser(
                req.getUsername(),
                req.getEmail()
        );
        keycloakUserService.assignRole(userId, "USER");
        return userId;
    }

    // ===== READ: list users =====
    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Map<String, Object>> getUsers() {
        return keycloakUserService.getUsers();
    }

    // ===== READ: user by id =====
    @GetMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> getUser(@PathVariable UUID id) {
        return keycloakUserService.getUserById(id);
    }

    // ===== UPDATE =====
    @PutMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public void updateUser(
            @PathVariable UUID id,
            @RequestBody UpdateUserRequest req
    ) {
        keycloakUserService.updateUser(id, req);
    }
}

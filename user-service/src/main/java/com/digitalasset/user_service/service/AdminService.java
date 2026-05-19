package com.digitalasset.user_service.service;

import com.digitalasset.user_service.config.KeycloakConfig;
import com.digitalasset.user_service.dto.response.AdminUserResponse;
import com.digitalasset.user_service.service.AuditService;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.entity.UserRole;
import com.digitalasset.user_service.entity.UserStatus;
import com.digitalasset.user_service.repository.UserRepository;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.UserResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminService {

    private final UserRepository userRepository;
    private final AuditService auditService;
    private final KeycloakAdminService keycloakAdminService;
    private final Keycloak keycloak;
    private final KeycloakConfig keycloakConfig;

    public User getUserById(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.PROFILE_NOT_FOUND));
    }

    @Transactional
    public void suspendUser(String adminId, String targetUserId, String reason) {
        User user = getUserById(targetUserId);
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw new RuntimeException("User is already suspended");
        }
        keycloakAdminService.disableUser(targetUserId);

        user.setStatus(UserStatus.SUSPENDED);
        userRepository.save(user);

        auditService.logEvent(adminId, "SUSPEND_USER", "internal", 
            Map.of("targetUserId", targetUserId, "reason", reason));
        
        // Also log on the target user's audit trail
        auditService.logEvent(targetUserId, "SUSPENDED_BY_ADMIN", "internal", 
            Map.of("adminId", adminId, "reason", reason));
    }

    @Transactional
    public void liftSuspension(String adminId, String targetUserId, String reason) {
        User user = getUserById(targetUserId);
        if (user.getStatus() != UserStatus.SUSPENDED) {
            throw new RuntimeException("User is not suspended");
        }
        keycloakAdminService.enableUser(targetUserId);

        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);

        auditService.logEvent(adminId, "LIFT_SUSPENSION", "internal", 
            Map.of("targetUserId", targetUserId, "reason", reason));
            
        auditService.logEvent(targetUserId, "SUSPENSION_LIFTED", "internal", 
            Map.of("adminId", adminId, "reason", reason));
    }

    @Transactional
    public void approveSeller(String adminId, String targetUserId) {
        User user = getUserById(targetUserId);
        if (user.getStatus() != UserStatus.PENDING_SELLER) {
            throw new RuntimeException("User is not pending seller approval");
        }
        user.setStatus(UserStatus.ACTIVE);
        user.setRole(UserRole.SELLER);
        userRepository.save(user);

        auditService.logEvent(adminId, "APPROVE_SELLER", "internal", Map.of("targetUserId", targetUserId));
        auditService.logEvent(targetUserId, "SELLER_APPROVED", "internal", Map.of("adminId", adminId));
    }

    @Transactional
    public void changeUserRole(String adminId, String targetUserId, String newRole) {
        User user = getUserById(targetUserId);
        UserRole roleEnum;
        try {
            roleEnum = UserRole.valueOf(newRole);
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid role: " + newRole);
        }
        if (user.getRole() == roleEnum) {
            return;
        }

        // Cập nhật Keycloak
        keycloakAdminService.updateUserRole(targetUserId, roleEnum.name());

        // Cập nhật database
        user.setRole(roleEnum);
        userRepository.save(user);

        // Audit log
        auditService.logEvent(adminId, "CHANGE_ROLE", "internal",
                Map.of("targetUserId", targetUserId, "newRole", newRole));
    }

    @Transactional
    public void deleteUser(String adminId, String targetUserId) {
        User user = getUserById(targetUserId);
        if (user.getStatus() == UserStatus.DELETED) {
            throw new RuntimeException("User already deleted");
        }

        keycloakAdminService.disableUser(targetUserId);

        // Soft delete trong database
        user.setStatus(UserStatus.DELETED);
        userRepository.save(user);

        auditService.logEvent(adminId, "DELETE_USER", "internal", Map.of("targetUserId", targetUserId));
    }

    public AdminUserResponse getUserByIdForAdmin(String userId) {
        User user = getUserById(userId);
        return AdminUserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .username(user.getUsername())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .avatar(user.getAvatar())
                .status(user.getStatus() != null ? user.getStatus().name() : "ACTIVE")
                .role(user.getRole().name())
                .phoneNumber(user.getPhoneNumber())
                .bio(user.getBio())
                .createdAt(user.getCreatedAt())
                .build();
    }
}

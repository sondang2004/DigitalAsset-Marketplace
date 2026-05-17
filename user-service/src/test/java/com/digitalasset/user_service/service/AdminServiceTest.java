package com.digitalasset.user_service.service;

import com.digitalasset.user_service.dto.response.AdminUserResponse;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.entity.UserRole;
import com.digitalasset.user_service.entity.UserStatus;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import com.digitalasset.user_service.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    @Mock
    private KeycloakAdminService keycloakAdminService;

    // Keycloak và KeycloakConfig không dùng trong logic chính, có thể mock rỗng
    @Mock
    private org.keycloak.admin.client.Keycloak keycloak;
    @Mock
    private com.digitalasset.user_service.config.KeycloakConfig keycloakConfig;

    @InjectMocks
    private AdminService adminService;

    private final String adminId = "admin-123";
    private final String targetUserId = "user-456";
    private final String reason = "Spam";

    // ==================== getUserById ====================
    @Test
    void getUserById_WhenExists_ShouldReturnUser() {
        User mockUser = User.builder()
                .id(targetUserId)
                .email("user@example.com")
                .build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(mockUser));

        User result = adminService.getUserById(targetUserId);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(targetUserId);
        verify(userRepository, times(1)).findById(targetUserId);
    }

    @Test
    void getUserById_WhenNotExists_ShouldThrowAppException() {
        when(userRepository.findById(targetUserId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.getUserById(targetUserId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PROFILE_NOT_FOUND);
    }

    // ==================== suspendUser ====================
    @Test
    void suspendUser_WhenUserActive_ShouldSuspend() {
        User user = User.builder()
                .id(targetUserId)
                .status(UserStatus.ACTIVE)
                .build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);

        adminService.suspendUser(adminId, targetUserId, reason);

        assertThat(user.getStatus()).isEqualTo(UserStatus.SUSPENDED);
        verify(userRepository, times(1)).save(user);
        verify(auditService, times(1)).logEvent(eq(adminId), eq("SUSPEND_USER"), eq("internal"), anyMap());
        verify(auditService, times(1)).logEvent(eq(targetUserId), eq("SUSPENDED_BY_ADMIN"), eq("internal"), anyMap());
    }

    @Test
    void suspendUser_WhenAlreadySuspended_ShouldThrowException() {
        User user = User.builder()
                .id(targetUserId)
                .status(UserStatus.SUSPENDED)
                .build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> adminService.suspendUser(adminId, targetUserId, reason))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("already suspended");
        verify(userRepository, never()).save(any());
    }

    // ==================== liftSuspension ====================
    @Test
    void liftSuspension_WhenSuspended_ShouldActivate() {
        User user = User.builder()
                .id(targetUserId)
                .status(UserStatus.SUSPENDED)
                .build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);

        adminService.liftSuspension(adminId, targetUserId, reason);

        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        verify(userRepository).save(user);
        verify(auditService).logEvent(eq(adminId), eq("LIFT_SUSPENSION"), eq("internal"), anyMap());
        verify(auditService).logEvent(eq(targetUserId), eq("SUSPENSION_LIFTED"), eq("internal"), anyMap());
    }

    @Test
    void liftSuspension_WhenNotSuspended_ShouldThrowException() {
        User user = User.builder().id(targetUserId).status(UserStatus.ACTIVE).build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> adminService.liftSuspension(adminId, targetUserId, reason))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("not suspended");
    }

    // ==================== approveSeller ====================
    @Test
    void approveSeller_WhenPendingSeller_ShouldApprove() {
        User user = User.builder()
                .id(targetUserId)
                .status(UserStatus.PENDING_SELLER)
                .role(UserRole.BUYER)
                .build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);

        adminService.approveSeller(adminId, targetUserId);

        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getRole()).isEqualTo(UserRole.SELLER);
        verify(userRepository).save(user);
        verify(auditService).logEvent(eq(adminId), eq("APPROVE_SELLER"), eq("internal"), anyMap());
        verify(auditService).logEvent(eq(targetUserId), eq("SELLER_APPROVED"), eq("internal"), anyMap());
    }

    @Test
    void approveSeller_WhenNotPendingSeller_ShouldThrowException() {
        User user = User.builder().id(targetUserId).status(UserStatus.ACTIVE).build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> adminService.approveSeller(adminId, targetUserId))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("not pending seller approval");
    }

    // ==================== changeUserRole ====================
    @Test
    void changeUserRole_ShouldUpdateRole() {
        User user = User.builder()
                .id(targetUserId)
                .role(UserRole.BUYER)
                .build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);
        doNothing().when(keycloakAdminService).updateUserRole(targetUserId, "SELLER");

        adminService.changeUserRole(adminId, targetUserId, "SELLER");

        assertThat(user.getRole()).isEqualTo(UserRole.SELLER);
        verify(keycloakAdminService).updateUserRole(targetUserId, "SELLER");
        verify(userRepository).save(user);
        verify(auditService).logEvent(eq(adminId), eq("CHANGE_ROLE"), eq("internal"), anyMap());
    }

    @Test
    void changeUserRole_WhenSameRole_ShouldDoNothing() {
        User user = User.builder().id(targetUserId).role(UserRole.SELLER).build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));

        adminService.changeUserRole(adminId, targetUserId, "SELLER");

        assertThat(user.getRole()).isEqualTo(UserRole.SELLER);
        verify(keycloakAdminService, never()).updateUserRole(any(), any());
        verify(userRepository, never()).save(any());
        verify(auditService, never()).logEvent(any(), any(), any(), any());
    }

    @Test
    void changeUserRole_WithInvalidRole_ShouldThrowException() {
        User user = User.builder().id(targetUserId).role(UserRole.BUYER).build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> adminService.changeUserRole(adminId, targetUserId, "INVALID"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Invalid role");
    }

    // ==================== deleteUser ====================
    @Test
    void deleteUser_ShouldSoftDelete() {
        User user = User.builder()
                .id(targetUserId)
                .status(UserStatus.ACTIVE)
                .build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);
        doNothing().when(keycloakAdminService).disableUser(targetUserId);

        adminService.deleteUser(adminId, targetUserId);

        assertThat(user.getStatus()).isEqualTo(UserStatus.DELETED);
        verify(keycloakAdminService).disableUser(targetUserId);
        verify(userRepository).save(user);
        verify(auditService).logEvent(eq(adminId), eq("DELETE_USER"), eq("internal"), anyMap());
    }

    @Test
    void deleteUser_WhenAlreadyDeleted_ShouldThrowException() {
        User user = User.builder().id(targetUserId).status(UserStatus.DELETED).build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> adminService.deleteUser(adminId, targetUserId))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("already deleted");
    }

    // ==================== getUserByIdForAdmin ====================
    @Test
    void getUserByIdForAdmin_ShouldReturnAdminUserResponse() {
        LocalDateTime now = LocalDateTime.now();
        User user = User.builder()
                .id(targetUserId)
                .email("user@example.com")
                .username("testuser")
                .firstName("First")
                .lastName("Last")
                .avatar("avatar.png")
                .status(UserStatus.ACTIVE)
                .role(UserRole.BUYER)
                .phoneNumber("0123456789")
                .bio("Bio")
                .createdAt(now)
                .build();
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(user));

        AdminUserResponse response = adminService.getUserByIdForAdmin(targetUserId);

        assertThat(response.getId()).isEqualTo(targetUserId);
        assertThat(response.getEmail()).isEqualTo("user@example.com");
        assertThat(response.getRole()).isEqualTo("BUYER");
        assertThat(response.getStatus()).isEqualTo("ACTIVE");
        assertThat(response.getCreatedAt()).isEqualTo(now);
    }
}
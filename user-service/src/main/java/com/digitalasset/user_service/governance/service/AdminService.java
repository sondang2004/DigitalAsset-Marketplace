package com.digitalasset.user_service.governance.service;

import com.digitalasset.user_service.audit.service.AuditService;
import com.digitalasset.user_service.identity.entity.User;
import com.digitalasset.user_service.identity.entity.UserRole;
import com.digitalasset.user_service.identity.entity.UserStatus;
import com.digitalasset.user_service.identity.repository.UserRepository;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminService {

    private final UserRepository userRepository;
    private final AuditService auditService;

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
}

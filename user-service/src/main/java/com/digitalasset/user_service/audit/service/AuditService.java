package com.digitalasset.user_service.audit.service;

import com.digitalasset.user_service.audit.entity.UserAuditLog;
import com.digitalasset.user_service.audit.repository.UserAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final UserAuditLogRepository auditLogRepository;

    public void logEvent(String userId, String action, String ipAddress, Map<String, Object> metadata) {
        try {
            UserAuditLog auditLog = UserAuditLog.builder()
                    .userId(userId)
                    .action(action)
                    .ipAddress(ipAddress)
                    .metadata(metadata)
                    .build();
            auditLogRepository.save(auditLog);
            log.info("Audit log saved: Action '{}' by user '{}'", action, userId);
        } catch (Exception e) {
            log.error("Failed to save audit log for user '{}' action '{}'", userId, action, e);
        }
    }
}

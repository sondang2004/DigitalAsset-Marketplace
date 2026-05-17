package com.digitalasset.user_service.service;

import com.digitalasset.user_service.entity.UserAuditLog;
import com.digitalasset.user_service.repository.UserAuditLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private UserAuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditService auditService;

    @Test
    void logEvent_ShouldSaveAuditLog() {
        String userId = "user123";
        String action = "LOGIN";
        String ipAddress = "127.0.0.1";
        Map<String, Object> metadata = Map.of("key", "value");

        auditService.logEvent(userId, action, ipAddress, metadata);

        ArgumentCaptor<UserAuditLog> captor = ArgumentCaptor.forClass(UserAuditLog.class);
        verify(auditLogRepository, times(1)).save(captor.capture());
        UserAuditLog savedLog = captor.getValue();

        assertThat(savedLog.getUserId()).isEqualTo(userId);
        assertThat(savedLog.getAction()).isEqualTo(action);
        assertThat(savedLog.getIpAddress()).isEqualTo(ipAddress);
        assertThat(savedLog.getMetadata()).isEqualTo(metadata);
    }

    @Test
    void logEvent_WhenException_ShouldNotThrow() {
        doThrow(new RuntimeException("DB error")).when(auditLogRepository).save(any());

        // Should not throw exception
        auditService.logEvent("user", "ACTION", "ip", Map.of());

        verify(auditLogRepository, times(1)).save(any());
    }
}
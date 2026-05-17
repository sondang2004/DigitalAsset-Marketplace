package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.SecurityLog;
import com.digitalasset.payment_service.dto.request.SecurityLogRequest;
import com.digitalasset.payment_service.dto.response.AdminLogResponse;
import com.digitalasset.payment_service.dto.response.AdminLogsSummary;
import com.digitalasset.payment_service.repository.SecurityLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SecurityLogServiceTest {

    @Mock
    private SecurityLogRepository securityLogRepository;

    @InjectMocks
    private SecurityLogService securityLogService;

    @Test
    void saveLog_ShouldPersistMappedSecurityLog() {
        UUID productId = UUID.randomUUID();
        UUID licenseId = UUID.randomUUID();
        SecurityLogRequest request = new SecurityLogRequest();
        request.setUserId("user-123");
        request.setUserEmail("user@example.com");
        request.setAction("DOWNLOAD");
        request.setProductId(productId);
        request.setProductName("Asset Pack");
        request.setIpAddress("127.0.0.1");
        request.setDeviceFingerprint("device");
        request.setRiskScore(0.91);
        request.setStatus("BLOCKED");
        request.setReason("High risk");
        request.setLicenseId(licenseId);

        securityLogService.saveLog(request);

        ArgumentCaptor<SecurityLog> captor = ArgumentCaptor.forClass(SecurityLog.class);
        verify(securityLogRepository).save(captor.capture());
        SecurityLog saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo("user-123");
        assertThat(saved.getProductId()).isEqualTo(productId);
        assertThat(saved.getLicenseId()).isEqualTo(licenseId);
        assertThat(saved.getRiskScore()).isEqualTo(0.91);
    }

    @Test
    void getLogs_WithDateRange_ShouldUseDateFilterAndMapFallbackFields() {
        SecurityLog log = SecurityLog.builder()
                .id(UUID.randomUUID())
                .userId("user-123")
                .action("DOWNLOAD")
                .productId(UUID.randomUUID())
                .ipAddress("127.0.0.1")
                .riskScore(0.4)
                .status("SUCCESS")
                .createdAt(LocalDateTime.now())
                .build();
        PageRequest pageable = PageRequest.of(0, 10);
        when(securityLogRepository.findByCreatedAtBetween(any(LocalDateTime.class), any(LocalDateTime.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(log)));

        Page<AdminLogResponse> result = securityLogService.getLogs("2026-05-01", "2026-05-17", null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUser()).isEqualTo("user-123");
        assertThat(result.getContent().get(0).getProduct()).isEqualTo(log.getProductId().toString());
        verify(securityLogRepository).findByCreatedAtBetween(any(LocalDateTime.class), any(LocalDateTime.class), eq(pageable));
    }

    @Test
    void getLogs_WithUserActionRiskAndDefault_ShouldChooseExpectedRepositoryMethods() {
        PageRequest pageable = PageRequest.of(0, 10);
        Page<SecurityLog> empty = Page.empty(pageable);
        when(securityLogRepository.findByUserIdContainingIgnoreCaseOrUserEmailContainingIgnoreCase("buyer", "buyer", pageable)).thenReturn(empty);
        when(securityLogRepository.findByAction("LOGIN", pageable)).thenReturn(empty);
        when(securityLogRepository.findByRiskScoreBetween(0.9, 1.0, pageable)).thenReturn(empty);
        when(securityLogRepository.findAll(pageable)).thenReturn(empty);

        securityLogService.getLogs(null, null, "buyer", null, null, pageable);
        securityLogService.getLogs(null, null, null, "LOGIN", null, pageable);
        securityLogService.getLogs(null, null, null, "ALL", "HIGH", pageable);
        securityLogService.getLogs(null, null, null, "ALL", "ALL", pageable);

        verify(securityLogRepository).findByUserIdContainingIgnoreCaseOrUserEmailContainingIgnoreCase("buyer", "buyer", pageable);
        verify(securityLogRepository).findByAction("LOGIN", pageable);
        verify(securityLogRepository).findByRiskScoreBetween(0.9, 1.0, pageable);
        verify(securityLogRepository).findAll(pageable);
    }

    @Test
    void getSummary_ShouldReturnRepositoryCounts() {
        when(securityLogRepository.countTodayLogs(any(LocalDateTime.class))).thenReturn(10L);
        when(securityLogRepository.countSuspiciousEvents()).thenReturn(4L);
        when(securityLogRepository.countBlockedActions()).thenReturn(3L);
        when(securityLogRepository.countHighRisk()).thenReturn(2L);

        AdminLogsSummary summary = securityLogService.getSummary();

        assertThat(summary.getTotalLogsToday()).isEqualTo(10);
        assertThat(summary.getSuspiciousEvents()).isEqualTo(4);
        assertThat(summary.getBlockedActions()).isEqualTo(3);
        assertThat(summary.getHighRisk()).isEqualTo(2);
    }
}

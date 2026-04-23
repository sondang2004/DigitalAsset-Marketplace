package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.SecurityLog;
import com.digitalasset.payment_service.dto.request.SecurityLogRequest;
import com.digitalasset.payment_service.dto.response.AdminLogResponse;
import com.digitalasset.payment_service.dto.response.AdminLogsSummary;
import com.digitalasset.payment_service.repository.SecurityLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class SecurityLogService {
    private final SecurityLogRepository securityLogRepository;

    @Transactional
    public void saveLog(SecurityLogRequest request) {
        SecurityLog securityLog = SecurityLog.builder()
                .userId(request.getUserId())
                .userEmail(request.getUserEmail())
                .action(request.getAction())
                .productId(request.getProductId())
                .productName(request.getProductName())
                .ipAddress(request.getIpAddress())
                .deviceFingerprint(request.getDeviceFingerprint())
                .riskScore(request.getRiskScore())
                .status(request.getStatus())
                .reason(request.getReason())
                .licenseId(request.getLicenseId())
                .build();
        securityLogRepository.save(securityLog);
        log.info("Saved security log for user: {}, action: {}", request.getUserId(), request.getAction());
    }

    public Page<AdminLogResponse> getLogs(String from, String to, String user, String action, String risk, Pageable pageable) {
        Page<SecurityLog> logs;
        if (from != null && to != null) {
            LocalDateTime start = LocalDate.parse(from).atStartOfDay();
            LocalDateTime end = LocalDate.parse(to).atTime(LocalTime.MAX);
            logs = securityLogRepository.findByCreatedAtBetween(start, end, pageable);
        } else if (user != null && !user.isBlank()) {
            logs = securityLogRepository.findByUserIdContainingIgnoreCaseOrUserEmailContainingIgnoreCase(user, user, pageable);
        } else if (action != null && !action.equals("ALL")) {
            logs = securityLogRepository.findByAction(action, pageable);
        } else if (risk != null && !risk.equals("ALL")) {
            double min, max;
            switch (risk) {
                case "LOW": min = 0; max = 0.7; break;
                case "MEDIUM": min = 0.7; max = 0.9; break;
                case "HIGH": min = 0.9; max = 1.0; break;
                default: min = 0; max = 1;
            }
            logs = securityLogRepository.findByRiskScoreBetween(min, max, pageable);
        } else {
            logs = securityLogRepository.findAll(pageable);
        }
        return logs.map(this::convertToResponse);
    }

    public AdminLogsSummary getSummary() {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        long totalLogsToday = securityLogRepository.countTodayLogs(startOfDay);
        long suspiciousEvents = securityLogRepository.countSuspiciousEvents();
        long blockedActions = securityLogRepository.countBlockedActions();
        long highRisk = securityLogRepository.countHighRisk();
        return new AdminLogsSummary(totalLogsToday, suspiciousEvents, blockedActions, highRisk);
    }

    private AdminLogResponse convertToResponse(SecurityLog log) {
        return AdminLogResponse.builder()
                .id(log.getId())
                .user(log.getUserEmail() != null ? log.getUserEmail() : log.getUserId())
                .userId(log.getUserId())
                .action(log.getAction())
                .product(log.getProductName() != null ? log.getProductName() : (log.getProductId() != null ? log.getProductId().toString() : "N/A"))
                .productId(log.getProductId())
                .ip(log.getIpAddress())
                .device(log.getDeviceFingerprint())
                .riskScore(log.getRiskScore())
                .status(log.getStatus())
                .reason(log.getReason())
                .licenseId(log.getLicenseId())
                .timestamp(log.getCreatedAt())
                .build();
    }
}

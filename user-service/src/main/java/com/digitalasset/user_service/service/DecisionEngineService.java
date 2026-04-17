package com.digitalasset.user_service.service;

import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.entity.UserStatus;
import com.digitalasset.user_service.dto.request.UserContextRequest;
import com.digitalasset.user_service.dto.response.UserContextResponse;
import com.digitalasset.user_service.entity.DeviceStatus;
import com.digitalasset.user_service.entity.UserDevice;
import com.digitalasset.user_service.repository.UserDeviceRepository;
import com.digitalasset.user_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DecisionEngineService {

//    private final UserService userService;
    private final UserRepository userRepository;
    private final UserDeviceRepository deviceRepository;
    private final RiskEngineService riskEngine;
    private final AuditService auditService;

    @Transactional
    public UserContextResponse evaluateAccess(UserContextRequest request) {

        // ⭐ Lấy userId từ request, không từ SecurityContext
        String userId = request.getUserId();

        // 1. Check Identity (Who is it? Are they suspended?)
        User user = userRepository.findById(userId)
                .orElse(null);

        if (user == null) {
            auditService.logEvent(userId, "ACCESS_DENIED", request.getIp(),
                    Map.of("reason", "USER_NOT_FOUND"));
            return generateDenial("USER_NOT_FOUND", 1.0);
        }

        if (user.getStatus() == UserStatus.SUSPENDED) {
            auditService.logEvent(user.getId(), "ACCESS_DENIED", request.getIp(),
                    Map.of("reason", "USER_SUSPENDED"));
            return generateDenial("USER_SUSPENDED", 1.0, user.getRole().name());
        }

        // 2. Load Device / Assess baseline trust
        Optional<UserDevice> optionalDevice = deviceRepository.findByDeviceHash(request.getDeviceHash());
        UserDevice device;
        boolean isNewDevice = false;

        if (optionalDevice.isEmpty()) {
            isNewDevice = true;
            device = UserDevice.builder()
                    .user(user)
                    .deviceHash(request.getDeviceHash())
                    .firstSeen(LocalDateTime.now())
                    .lastSeen(LocalDateTime.now())
                    .status(DeviceStatus.ACTIVE)
                    .riskScore(0.5)
                    .build();
            deviceRepository.save(device);
            auditService.logEvent(user.getId(), "UNREGISTERED_DEVICE_SEEN", request.getIp(),
                    Map.of("deviceHash", request.getDeviceHash()));
        } else {
            device = optionalDevice.get();
            device.setLastSeen(LocalDateTime.now());
            deviceRepository.save(device);
        }

        // 3. Security (Is the device blocked?)
        if (device.getStatus() == DeviceStatus.BLOCKED) {
            auditService.logEvent(user.getId(), "ACCESS_DENIED", request.getIp(),
                    Map.of("reason", "DEVICE_BLOCKED"));
            return generateDenial("DEVICE_BLOCKED", device.getRiskScore(), user.getRole().name());
        }

        if (device.getStatus() == DeviceStatus.FLAGGED && "DOWNLOAD".equalsIgnoreCase(request.getAction())) {
            auditService.logEvent(user.getId(), "ACCESS_DENIED", request.getIp(),
                    Map.of("reason", "DEVICE_FLAGGED_DOWNLOAD"));
            return generateDenial("DEVICE_FLAGGED", device.getRiskScore(), user.getRole().name());
        }

        // 4. Calculate Dynamic Risk
        double computedRisk = riskEngine.calculateDynamicRisk(device, request.getIp(), request.getAction());
        if (computedRisk > 0.8) {
            device.setStatus(DeviceStatus.FLAGGED);
            device.setRiskScore(computedRisk);
            deviceRepository.save(device);

            auditService.logEvent(user.getId(), "ACCESS_DENIED", request.getIp(),
                    Map.of("reason", "HIGH_RISK_SCORE", "score", computedRisk));
            return generateDenial("RISK_SCORE_TOO_HIGH", computedRisk, user.getRole().name());
        }

        // Access Allowed
        auditService.logEvent(user.getId(), "ACCESS_GRANTED", request.getIp(),
                Map.of("action", request.getAction()));

        return UserContextResponse.builder()
                .allowed(true)
                .role(user.getRole().name())
                .riskScore(computedRisk)
                .reason(isNewDevice ? "NEW_DEVICE_ALLOWED" : "DEVICE_TRUSTED")
                .build();
    }

    private UserContextResponse generateDenial(String reason, double riskScore) {
        return generateDenial(reason, riskScore, "UNKNOWN");
    }

    private UserContextResponse generateDenial(String reason, double riskScore, String role) {
        return UserContextResponse.builder()
                .allowed(false)
                .role(role)
                .riskScore(riskScore)
                .reason(reason)
                .build();
    }
}

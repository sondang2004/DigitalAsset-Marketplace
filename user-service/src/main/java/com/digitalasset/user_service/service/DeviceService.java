package com.digitalasset.user_service.service;

import com.digitalasset.user_service.service.AuditService;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.service.UserService;
import com.digitalasset.user_service.entity.DeviceStatus;
import com.digitalasset.user_service.entity.UserDevice;
import com.digitalasset.user_service.repository.UserDeviceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeviceService {

    private final UserDeviceRepository deviceRepository;
    private final UserService userService;
    private final AuditService auditService;

    public List<UserDevice> getUserDevices(String userId) {
        return deviceRepository.findByUserId(userId);
    }

    @Transactional
    public void deleteDevice(String userId, String deviceHash) {
        Optional<UserDevice> optionalDevice = deviceRepository.findByDeviceHash(deviceHash);
        if (optionalDevice.isPresent()) {
            UserDevice device = optionalDevice.get();
            if (device.getUser().getId().equals(userId)) {
                deviceRepository.delete(device);
                auditService.logEvent(userId, "DELETE_DEVICE", "internal", Map.of("deviceHash", deviceHash));
            } else {
                throw new RuntimeException("Unauthorized device deletion");
            }
        } else {
            throw new RuntimeException("Device not found");
        }
    }

    @Transactional
    public void updateDeviceTrust(String userId, String deviceHash, String status) {
        DeviceStatus deviceStatus;
        try {
            deviceStatus = DeviceStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid device status");
        }

        Optional<UserDevice> optionalDevice = deviceRepository.findByDeviceHash(deviceHash);
        if (optionalDevice.isPresent()) {
            UserDevice device = optionalDevice.get();
            if (device.getUser().getId().equals(userId)) {
                device.setStatus(deviceStatus);
                deviceRepository.save(device);
                auditService.logEvent(userId, "UPDATE_DEVICE_TRUST", "internal", 
                        Map.of("deviceHash", deviceHash, "status", deviceStatus.name()));
            } else {
                throw new RuntimeException("Unauthorized device update");
            }
        } else {
            throw new RuntimeException("Device not found");
        }
    }

    @Transactional
    public void registerOrUpdateDevice(String userId, String deviceHash, String deviceName, String userAgent) {
        Optional<UserDevice> optionalDevice = deviceRepository.findByDeviceHash(deviceHash);
        UserDevice device;
        if (optionalDevice.isPresent()) {
            device = optionalDevice.get();
            device.setLastSeen(LocalDateTime.now());
            device.setUserAgent(userAgent);
            device.setDeviceName(deviceName);
        } else {
            JwtAuthenticationToken authentication =
                    (JwtAuthenticationToken) SecurityContextHolder.getContext().getAuthentication();

            Jwt jwt = authentication.getToken();

            User user = userService.getUserById(userId, jwt);
            device = UserDevice.builder()
                    .user(user)
                    .deviceHash(deviceHash)
                    .deviceName(deviceName)
                    .userAgent(userAgent)
                    .firstSeen(LocalDateTime.now())
                    .lastSeen(LocalDateTime.now())
                    .status(DeviceStatus.ACTIVE)
                    .riskScore(0.0)
                    .build();
            auditService.logEvent(userId, "NEW_DEVICE", "internal", Map.of("deviceHash", deviceHash, "userAgent", userAgent));
        }
        deviceRepository.save(device);
    }
}

package com.digitalasset.user_service.service;

import com.digitalasset.user_service.dto.request.UserContextRequest;
import com.digitalasset.user_service.dto.response.UserContextResponse;
import com.digitalasset.user_service.entity.*;
import com.digitalasset.user_service.repository.UserDeviceRepository;
import com.digitalasset.user_service.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DecisionEngineServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserDeviceRepository deviceRepository;

    @Mock
    private RiskEngineService riskEngine;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private DecisionEngineService decisionEngineService;

    private final String userId = "user123";
    private final String deviceHash = "deviceHash123";
    private final String ip = "192.168.1.1";

    @Test
    void evaluateAccess_UserNotFound_ShouldDeny() {
        UserContextRequest request = new UserContextRequest();
        request.setUserId(userId);
        request.setDeviceHash(deviceHash);
        request.setIp(ip);
        request.setAction("DOWNLOAD");

        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        UserContextResponse response = decisionEngineService.evaluateAccess(request);

        assertThat(response.isAllowed()).isFalse();
        assertThat(response.getReason()).isEqualTo("USER_NOT_FOUND");
        assertThat(response.getRiskScore()).isEqualTo(1.0);
        verify(auditService).logEvent(eq(userId), eq("ACCESS_DENIED"), eq(ip),
                argThat(map -> map.get("reason").equals("USER_NOT_FOUND")));
    }

    @Test
    void evaluateAccess_UserSuspended_ShouldDeny() {
        User user = User.builder().id(userId).status(UserStatus.SUSPENDED).role(UserRole.BUYER).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        UserContextRequest request = new UserContextRequest();
        request.setUserId(userId);
        request.setDeviceHash(deviceHash);
        request.setIp(ip);

        UserContextResponse response = decisionEngineService.evaluateAccess(request);

        assertThat(response.isAllowed()).isFalse();
        assertThat(response.getReason()).isEqualTo("USER_SUSPENDED");
        verify(auditService).logEvent(eq(userId), eq("ACCESS_DENIED"), eq(ip),
                argThat(map -> map.get("reason").equals("USER_SUSPENDED")));
    }

    @Test
    void evaluateAccess_NewDevice_ShouldAllowAndLog() {
        User user = User.builder().id(userId).status(UserStatus.ACTIVE).role(UserRole.BUYER).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.empty());
        when(riskEngine.calculateDynamicRisk(any(), any(), any())).thenReturn(0.3);
        when(deviceRepository.save(any(UserDevice.class))).thenAnswer(i -> i.getArgument(0));

        UserContextRequest request = new UserContextRequest();
        request.setUserId(userId);
        request.setDeviceHash(deviceHash);
        request.setIp(ip);
        request.setAction("DOWNLOAD");

        UserContextResponse response = decisionEngineService.evaluateAccess(request);

        assertThat(response.isAllowed()).isTrue();
        assertThat(response.getReason()).isEqualTo("NEW_DEVICE_ALLOWED");
        assertThat(response.getRiskScore()).isEqualTo(0.3);
        assertThat(response.getRole()).isEqualTo("BUYER");

        // Verify device saved
        ArgumentCaptor<UserDevice> deviceCaptor = ArgumentCaptor.forClass(UserDevice.class);
        verify(deviceRepository, times(1)).save(deviceCaptor.capture());
        UserDevice savedDevice = deviceCaptor.getValue();
        assertThat(savedDevice.getDeviceHash()).isEqualTo(deviceHash);
        assertThat(savedDevice.getStatus()).isEqualTo(DeviceStatus.ACTIVE);
        assertThat(savedDevice.getRiskScore()).isEqualTo(0.5); // initial risk

        verify(auditService).logEvent(eq(userId), eq("UNREGISTERED_DEVICE_SEEN"), eq(ip),
                argThat(map -> map.get("deviceHash").equals(deviceHash)));
        verify(auditService).logEvent(eq(userId), eq("ACCESS_GRANTED"), eq(ip),
                argThat(map -> map.get("action").equals("DOWNLOAD")));
    }

    @Test
    void evaluateAccess_ExistingDevice_ShouldUpdateLastSeen() {
        User user = User.builder().id(userId).status(UserStatus.ACTIVE).role(UserRole.BUYER).build();
        UserDevice existingDevice = UserDevice.builder()
                .deviceHash(deviceHash)
                .user(user)
                .status(DeviceStatus.ACTIVE)
                .riskScore(0.2)
                .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.of(existingDevice));
        when(riskEngine.calculateDynamicRisk(any(), any(), any())).thenReturn(0.25);

        UserContextRequest request = new UserContextRequest();
        request.setUserId(userId);
        request.setDeviceHash(deviceHash);
        request.setIp(ip);
        request.setAction("VIEW");

        UserContextResponse response = decisionEngineService.evaluateAccess(request);

        assertThat(response.isAllowed()).isTrue();
        assertThat(response.getReason()).isEqualTo("DEVICE_TRUSTED");
        verify(deviceRepository).save(existingDevice);
        assertThat(existingDevice.getLastSeen()).isNotNull();
        verify(auditService).logEvent(eq(userId), eq("ACCESS_GRANTED"), eq(ip), anyMap());
    }

    @Test
    void evaluateAccess_DeviceBlocked_ShouldDeny() {
        User user = User.builder().id(userId).status(UserStatus.ACTIVE).role(UserRole.BUYER).build();
        UserDevice blockedDevice = UserDevice.builder()
                .deviceHash(deviceHash)
                .user(user)
                .status(DeviceStatus.BLOCKED)
                .riskScore(0.9)
                .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.of(blockedDevice));

        UserContextRequest request = new UserContextRequest();
        request.setUserId(userId);
        request.setDeviceHash(deviceHash);
        request.setIp(ip);

        UserContextResponse response = decisionEngineService.evaluateAccess(request);

        assertThat(response.isAllowed()).isFalse();
        assertThat(response.getReason()).isEqualTo("DEVICE_BLOCKED");
        verify(auditService).logEvent(eq(userId), eq("ACCESS_DENIED"), eq(ip),
                argThat(map -> map.get("reason").equals("DEVICE_BLOCKED")));
    }

    @Test
    void evaluateAccess_DeviceFlaggedAndDownloadAction_ShouldDeny() {
        User user = User.builder().id(userId).status(UserStatus.ACTIVE).role(UserRole.BUYER).build();
        UserDevice flaggedDevice = UserDevice.builder()
                .deviceHash(deviceHash)
                .user(user)
                .status(DeviceStatus.FLAGGED)
                .riskScore(0.7)
                .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.of(flaggedDevice));

        UserContextRequest request = new UserContextRequest();
        request.setUserId(userId);
        request.setDeviceHash(deviceHash);
        request.setIp(ip);
        request.setAction("DOWNLOAD");

        UserContextResponse response = decisionEngineService.evaluateAccess(request);

        assertThat(response.isAllowed()).isFalse();
        assertThat(response.getReason()).isEqualTo("DEVICE_FLAGGED");
        verify(auditService).logEvent(eq(userId), eq("ACCESS_DENIED"), eq(ip),
                argThat(map -> map.get("reason").equals("DEVICE_FLAGGED_DOWNLOAD")));
    }

    @Test
    void evaluateAccess_HighRiskScore_ShouldFlagAndDeny() {
        User user = User.builder().id(userId).status(UserStatus.ACTIVE).role(UserRole.BUYER).build();
        UserDevice device = UserDevice.builder()
                .deviceHash(deviceHash)
                .user(user)
                .status(DeviceStatus.ACTIVE)
                .riskScore(0.5)
                .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.of(device));
        when(riskEngine.calculateDynamicRisk(any(), any(), any())).thenReturn(0.9);
        when(deviceRepository.save(any(UserDevice.class))).thenAnswer(i -> i.getArgument(0));

        UserContextRequest request = new UserContextRequest();
        request.setUserId(userId);
        request.setDeviceHash(deviceHash);
        request.setIp(ip);
        request.setAction("DOWNLOAD");

        UserContextResponse response = decisionEngineService.evaluateAccess(request);

        assertThat(response.isAllowed()).isFalse();
        assertThat(response.getReason()).isEqualTo("RISK_SCORE_TOO_HIGH");
        assertThat(response.getRiskScore()).isEqualTo(0.9);
        assertThat(device.getStatus()).isEqualTo(DeviceStatus.FLAGGED);
        assertThat(device.getRiskScore()).isEqualTo(0.9);
        verify(deviceRepository, times(2)).save(device);
        verify(auditService).logEvent(eq(userId), eq("ACCESS_DENIED"), eq(ip),
                argThat(map -> map.get("reason").equals("HIGH_RISK_SCORE")));
    }
}
package com.digitalasset.user_service.internal.service;

import com.digitalasset.user_service.audit.service.AuditService;
import com.digitalasset.user_service.identity.entity.User;
import com.digitalasset.user_service.identity.entity.UserRole;
import com.digitalasset.user_service.identity.entity.UserStatus;
import com.digitalasset.user_service.identity.service.UserService;
import com.digitalasset.user_service.internal.dto.UserContextRequest;
import com.digitalasset.user_service.internal.dto.UserContextResponse;
import com.digitalasset.user_service.security.entity.DeviceStatus;
import com.digitalasset.user_service.security.entity.UserDevice;
import com.digitalasset.user_service.security.repository.UserDeviceRepository;
import com.digitalasset.user_service.security.service.RiskEngineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DecisionEngineServiceTest {

    @Mock
    private UserService userService;
    @Mock
    private UserDeviceRepository deviceRepository;
    @Mock
    private RiskEngineService riskEngine;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private DecisionEngineService decisionEngine;

    private User activeUser;
    private User suspendedUser;
    private UserDevice activeDevice;
    private UserDevice blockedDevice;
    private UserContextRequest request;

    @BeforeEach
    void setUp() {
        activeUser = User.builder().id("user-1").status(UserStatus.ACTIVE).role(UserRole.BUYER).build();
        suspendedUser = User.builder().id("user-2").status(UserStatus.SUSPENDED).role(UserRole.BUYER).build();
        
        activeDevice = UserDevice.builder().deviceHash("hash-1").status(DeviceStatus.ACTIVE).riskScore(0.1).build();
        blockedDevice = UserDevice.builder().deviceHash("hash-2").status(DeviceStatus.BLOCKED).riskScore(0.9).build();

        request = new UserContextRequest();
        request.setUserId("user-1");
        request.setDeviceHash("hash-1");
        request.setIp("192.168.1.1");
        request.setAction("DOWNLOAD");
    }

    @Test
    void shouldDenySuspendedUser() {
        request.setUserId("user-2");
        when(userService.getUserById("user-2")).thenReturn(suspendedUser);

        UserContextResponse response = decisionEngine.evaluateAccess(request);

        assertFalse(response.isAllowed());
        assertEquals("USER_SUSPENDED", response.getReason());
        assertEquals(1.0, response.getRiskScore());
        verify(auditService).logEvent(eq("user-2"), eq("ACCESS_DENIED"), anyString(), anyMap());
    }

    @Test
    void shouldDenyBlockedDevice() {
        request.setDeviceHash("hash-2");
        when(userService.getUserById("user-1")).thenReturn(activeUser);
        when(deviceRepository.findByDeviceHash("hash-2")).thenReturn(Optional.of(blockedDevice));

        UserContextResponse response = decisionEngine.evaluateAccess(request);

        assertFalse(response.isAllowed());
        assertEquals("DEVICE_BLOCKED", response.getReason());
        verify(auditService).logEvent(eq("user-1"), eq("ACCESS_DENIED"), anyString(), anyMap());
    }

    @Test
    void shouldAllowTrustedDeviceWithLowRisk() {
        when(userService.getUserById("user-1")).thenReturn(activeUser);
        when(deviceRepository.findByDeviceHash("hash-1")).thenReturn(Optional.of(activeDevice));
        when(riskEngine.calculateDynamicRisk(any(), anyString(), anyString())).thenReturn(0.15);

        UserContextResponse response = decisionEngine.evaluateAccess(request);

        assertTrue(response.isAllowed());
        assertEquals("DEVICE_TRUSTED", response.getReason());
        assertEquals(0.15, response.getRiskScore());
        verify(auditService).logEvent(eq("user-1"), eq("ACCESS_GRANTED"), anyString(), anyMap());
    }
    
    @Test
    void shouldDenyHighRiskScoreAndFlagDevice() {
        when(userService.getUserById("user-1")).thenReturn(activeUser);
        when(deviceRepository.findByDeviceHash("hash-1")).thenReturn(Optional.of(activeDevice));
        when(riskEngine.calculateDynamicRisk(any(), anyString(), anyString())).thenReturn(0.85); // High risk

        UserContextResponse response = decisionEngine.evaluateAccess(request);

        assertFalse(response.isAllowed());
        assertEquals("RISK_SCORE_TOO_HIGH", response.getReason());
        assertEquals(DeviceStatus.FLAGGED, activeDevice.getStatus()); // Verify it was auto-flagged
        verify(deviceRepository, times(2)).save(activeDevice);
    }
}

package com.digitalasset.user_service.service;

import com.digitalasset.user_service.entity.DeviceStatus;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.entity.UserDevice;
import com.digitalasset.user_service.repository.UserDeviceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock
    private UserDeviceRepository deviceRepository;

    @Mock
    private UserService userService;

    @Mock
    private AuditService auditService;

    @Mock
    private Jwt jwt;

    @InjectMocks
    private DeviceService deviceService;

    private final String userId = "user123";
    private final String deviceHash = "deviceHash123";
    private final UUID deviceId = UUID.randomUUID();

    @Test
    void getUserDevices_ShouldReturnList() {
        UserDevice device = UserDevice.builder().id(deviceId).deviceHash(deviceHash).build();
        when(deviceRepository.findByUserId(userId)).thenReturn(List.of(device));

        List<UserDevice> result = deviceService.getUserDevices(userId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDeviceHash()).isEqualTo(deviceHash);
    }

    @Test
    void deleteDevice_WhenExistsAndOwned_ShouldDelete() {
        User user = User.builder().id(userId).build();
        UserDevice device = UserDevice.builder().id(deviceId).user(user).deviceHash(deviceHash).build();
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.of(device));

        deviceService.deleteDevice(userId, deviceHash);

        verify(deviceRepository).delete(device);
        verify(auditService).logEvent(eq(userId), eq("DELETE_DEVICE"), eq("internal"),
                argThat(map -> map.get("deviceHash").equals(deviceHash)));
    }

    @Test
    void deleteDevice_WhenNotOwned_ShouldThrow() {
        User otherUser = User.builder().id("other").build();
        UserDevice device = UserDevice.builder().id(deviceId).user(otherUser).deviceHash(deviceHash).build();
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.of(device));

        assertThatThrownBy(() -> deviceService.deleteDevice(userId, deviceHash))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Unauthorized device deletion");
        verify(deviceRepository, never()).delete(any());
    }

    @Test
    void deleteDevice_WhenNotFound_ShouldThrow() {
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> deviceService.deleteDevice(userId, deviceHash))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Device not found");
    }

    @Test
    void updateDeviceTrust_ShouldUpdateStatus() {
        User user = User.builder().id(userId).build();
        UserDevice device = UserDevice.builder().id(deviceId).user(user).deviceHash(deviceHash).status(DeviceStatus.ACTIVE).build();
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.of(device));

        deviceService.updateDeviceTrust(userId, deviceHash, "BLOCKED");

        assertThat(device.getStatus()).isEqualTo(DeviceStatus.BLOCKED);
        verify(deviceRepository).save(device);
        verify(auditService).logEvent(eq(userId), eq("UPDATE_DEVICE_TRUST"), eq("internal"),
                argThat(map -> map.get("status").equals("BLOCKED") && map.get("deviceHash").equals(deviceHash)));
    }

    @Test
    void updateDeviceTrust_InvalidStatus_ShouldThrow() {
        assertThatThrownBy(() -> deviceService.updateDeviceTrust(userId, deviceHash, "INVALID"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Invalid device status");
    }

    @Test
    void updateDeviceTrust_DeviceNotFound_ShouldThrow() {
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> deviceService.updateDeviceTrust(userId, deviceHash, "ACTIVE"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Device not found");
    }

    @Test
    void registerOrUpdateDevice_WhenNewDevice_ShouldCreate() {
        // Setup security context with Jwt
        JwtAuthenticationToken authToken = mock(JwtAuthenticationToken.class);
        when(authToken.getToken()).thenReturn(jwt);
        SecurityContextHolder.getContext().setAuthentication(authToken);

        User user = User.builder().id(userId).build();
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.empty());
        when(userService.getUserById(eq(userId), any(Jwt.class))).thenReturn(user);
        when(deviceRepository.save(any(UserDevice.class))).thenAnswer(i -> i.getArgument(0));

        deviceService.registerOrUpdateDevice(userId, deviceHash, "My Device", "Mozilla/5.0");

        ArgumentCaptor<UserDevice> captor = ArgumentCaptor.forClass(UserDevice.class);
        verify(deviceRepository).save(captor.capture());
        UserDevice savedDevice = captor.getValue();
        assertThat(savedDevice.getDeviceHash()).isEqualTo(deviceHash);
        assertThat(savedDevice.getDeviceName()).isEqualTo("My Device");
        assertThat(savedDevice.getUserAgent()).isEqualTo("Mozilla/5.0");
        assertThat(savedDevice.getStatus()).isEqualTo(DeviceStatus.ACTIVE);
        assertThat(savedDevice.getRiskScore()).isEqualTo(0.0);
        verify(auditService).logEvent(eq(userId), eq("NEW_DEVICE"), eq("internal"),
                argThat(map -> map.get("deviceHash").equals(deviceHash)));
    }

    @Test
    void registerOrUpdateDevice_WhenExistingDevice_ShouldUpdateLastSeen() {
        User user = User.builder().id(userId).build();
        UserDevice existingDevice = UserDevice.builder()
                .id(deviceId)
                .user(user)
                .deviceHash(deviceHash)
                .deviceName("Old Name")
                .userAgent("Old UA")
                .status(DeviceStatus.ACTIVE)
                .firstSeen(LocalDateTime.now().minusDays(1))
                .build();
        when(deviceRepository.findByDeviceHash(deviceHash)).thenReturn(Optional.of(existingDevice));

        deviceService.registerOrUpdateDevice(userId, deviceHash, "New Name", "New UA");

        assertThat(existingDevice.getDeviceName()).isEqualTo("New Name");
        assertThat(existingDevice.getUserAgent()).isEqualTo("New UA");
        assertThat(existingDevice.getLastSeen()).isNotNull();
        verify(deviceRepository).save(existingDevice);
        verify(auditService, never()).logEvent(any(), any(), any(), any());
    }
}
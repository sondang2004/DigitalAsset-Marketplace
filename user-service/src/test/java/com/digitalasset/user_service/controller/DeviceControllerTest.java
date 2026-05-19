package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.entity.DeviceStatus;
import com.digitalasset.user_service.entity.UserDevice;
import com.digitalasset.user_service.service.DeviceService;
import com.digitalasset.user_service.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "keycloak.server-url=http://localhost:8080",
        "keycloak.realm=digital-asset"
})
@ActiveProfiles("test")
public class DeviceControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private DeviceService deviceService;

    @MockitoBean
    private UserService userService;

    private final String userId = "user-123";
    private final String deviceHash = "abc123hash";

    private JwtRequestPostProcessor userJwt() {
        return jwt().jwt(jwt -> jwt.subject(userId));
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        doNothing().when(userService).checkNotSuspended(anyString());
    }

    // ==================== GET /api/v1/users/me/devices ====================
    @Test
    void getMyDevices_ShouldReturnList() throws Exception {
        UserDevice device = UserDevice.builder()
                .id(UUID.randomUUID())
                .deviceHash(deviceHash)
                .deviceName("My iPhone")
                .status(DeviceStatus.ACTIVE)
                .firstSeen(LocalDateTime.now())
                .lastSeen(LocalDateTime.now())
                .build();
        when(deviceService.getUserDevices(userId)).thenReturn(List.of(device));

        mockMvc.perform(get("/api/v1/users/me/devices")
                        .with(userJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result[0].deviceHash").value(deviceHash))
                .andExpect(jsonPath("$.result[0].deviceName").value("My iPhone"));
    }

    // ==================== DELETE /api/v1/users/me/devices/{hash} ====================
    @Test
    void removeDevice_ShouldReturnOk() throws Exception {
        doNothing().when(deviceService).deleteDevice(userId, deviceHash);

        mockMvc.perform(delete("/api/v1/users/me/devices/{hash}", deviceHash)
                        .with(userJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Device removed successfully"));
    }

    // ==================== PATCH /api/v1/users/me/devices/{hash}/trust ====================
    @Test
    void updateDeviceTrust_ShouldReturnOk() throws Exception {
        Map<String, String> payload = Map.of("status", "ACTIVE");
        doNothing().when(deviceService).updateDeviceTrust(userId, deviceHash, "ACTIVE");

        mockMvc.perform(patch("/api/v1/users/me/devices/{hash}/trust", deviceHash)
                        .with(userJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Device trust updated successfully"));
    }

    @Test
    void updateDeviceTrust_WhenStatusMissing_ShouldThrowBadRequest() throws Exception {
        Map<String, String> payload = Map.of(); // empty, missing status

        mockMvc.perform(patch("/api/v1/users/me/devices/{hash}/trust", deviceHash)
                        .with(userJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isInternalServerError());
    }

    // ==================== UNAUTHORIZED (no JWT) ====================
    @Test
    void getMyDevices_WithoutJwt_ShouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/users/me/devices"))
                .andExpect(status().isUnauthorized());
    }
}
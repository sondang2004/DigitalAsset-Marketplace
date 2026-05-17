package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.service.AdminService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doNothing;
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
public class InternalUserControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private AdminService adminService;

    private final String targetUserId = "user-456";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .build(); // internal endpoints permitAll, no springSecurity needed
    }

    @Test
    void suspendUserInternal_ShouldReturnOk() throws Exception {
        Map<String, String> payload = Map.of("reason", "Fraud detected");
        doNothing().when(adminService).suspendUser(eq("system"), eq(targetUserId), eq("Fraud detected"));

        mockMvc.perform(put("/internal/users/{userId}/suspend", targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("User suspended successfully"));
    }

    @Test
    void suspendUserInternal_WithoutReason_ShouldUseDefaultReason() throws Exception {
        // payload null or empty, default reason "Suspended by system"
        doNothing().when(adminService).suspendUser(eq("system"), eq(targetUserId), eq("Suspended by system"));

        mockMvc.perform(put("/internal/users/{userId}/suspend", targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")) // empty object
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User suspended successfully"));
    }

    @Test
    void liftSuspensionInternal_ShouldReturnOk() throws Exception {
        Map<String, String> payload = Map.of("reason", "Mistake");
        doNothing().when(adminService).liftSuspension(eq("system"), eq(targetUserId), eq("Mistake"));

        mockMvc.perform(delete("/internal/users/{userId}/suspend", targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Suspension lifted successfully"));
    }

    @Test
    void liftSuspensionInternal_WithoutPayload_ShouldUseDefaultReason() throws Exception {
        doNothing().when(adminService).liftSuspension(eq("system"), eq(targetUserId), eq("Lifted by system"));

        mockMvc.perform(delete("/internal/users/{userId}/suspend", targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Suspension lifted successfully"));
    }
}
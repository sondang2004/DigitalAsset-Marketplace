package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.request.UserContextRequest;
import com.digitalasset.user_service.dto.response.UserContextResponse;
import com.digitalasset.user_service.service.DecisionEngineService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
public class InternalControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private DecisionEngineService decisionEngine;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .build(); // No springSecurity() for internal endpoints (permitAll)
    }

    @Test
    void evaluateContext_ShouldReturnResponse() throws Exception {
        UserContextRequest request = new UserContextRequest();
        request.setUserId("user123");
        request.setDeviceHash("deviceHash");
        request.setIp("127.0.0.1");
        request.setAction("DOWNLOAD");

        UserContextResponse mockResponse = UserContextResponse.builder()
                .allowed(true)
                .role("BUYER")
                .riskScore(0.2)
                .reason("TRUSTED_DEVICE")
                .build();

        when(decisionEngine.evaluateAccess(any(UserContextRequest.class))).thenReturn(mockResponse);

        mockMvc.perform(post("/internal/user-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true))
                .andExpect(jsonPath("$.role").value("BUYER"))
                .andExpect(jsonPath("$.riskScore").value(0.2))
                .andExpect(jsonPath("$.reason").value("TRUSTED_DEVICE"));
    }

    @Test
    void evaluateContext_WhenAccessDenied_ShouldReturnNotAllowed() throws Exception {
        UserContextRequest request = new UserContextRequest();
        request.setUserId("suspendedUser");
        request.setDeviceHash("badDevice");

        UserContextResponse deniedResponse = UserContextResponse.builder()
                .allowed(false)
                .role("BUYER")
                .riskScore(0.95)
                .reason("USER_SUSPENDED")
                .build();

        when(decisionEngine.evaluateAccess(any(UserContextRequest.class))).thenReturn(deniedResponse);

        mockMvc.perform(post("/internal/user-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false))
                .andExpect(jsonPath("$.reason").value("USER_SUSPENDED"));
    }
}
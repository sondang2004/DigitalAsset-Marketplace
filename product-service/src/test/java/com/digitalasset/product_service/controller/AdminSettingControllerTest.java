package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.request.PlatformSettingsRequest;
import com.digitalasset.product_service.dto.response.PlatformSettingsResponse;
import com.digitalasset.product_service.service.PlatformSettingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.listener.direct.auto-startup=false"
})
@ActiveProfiles("test")
public class AdminSettingControllerTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean protected RabbitTemplate rabbitTemplate;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private PlatformSettingService platformSettingService;

    private JwtRequestPostProcessor adminJwt() {
        return jwt().jwt(jwt -> jwt
                .subject("admin-id")
                .claim("realm_access", Map.of("roles", List.of("ADMIN")))
        ).authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    private JwtRequestPostProcessor userJwt() {
        return jwt().jwt(jwt -> jwt
                .subject("user-id")
                .claim("realm_access", Map.of("roles", List.of("USER")))
        ).authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void getSettings_ShouldReturnOk() throws Exception {
        PlatformSettingsResponse response = PlatformSettingsResponse.builder()
                .commission(15)
                .maxUploadSize(1024)
                .allowedTypes(List.of("image/png"))
                .build();
        when(platformSettingService.getSettings()).thenReturn(response);

        mockMvc.perform(get("/api/v1/admin/settings")
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.commission").value(15));
    }

    @Test
    void updateSettings_ShouldReturnOk() throws Exception {
        PlatformSettingsRequest request = new PlatformSettingsRequest();
        request.setCommission(20);
        doNothing().when(platformSettingService).updateSettings(any());

        mockMvc.perform(put("/api/v1/admin/settings")
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Success"));
    }

    @Test
    void withoutAdminRole_ShouldReturnForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/settings")
                        .with(userJwt()))
                .andExpect(status().isForbidden());
    }
}
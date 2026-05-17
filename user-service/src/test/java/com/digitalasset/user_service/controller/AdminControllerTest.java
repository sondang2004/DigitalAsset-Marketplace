package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.request.ChangeRoleRequest;
import com.digitalasset.user_service.dto.response.AdminUserResponse;
import com.digitalasset.user_service.dto.response.BecomeSellerResponse;
import com.digitalasset.user_service.service.AdminService;
import com.digitalasset.user_service.service.SellerRequestService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "keycloak.server-url=http://localhost:8080",
        "keycloak.realm=digital-asset"
})
@ActiveProfiles("test")
public class AdminControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private AdminService adminService;

    @MockitoBean
    private SellerRequestService sellerRequestService;

    private final String adminId = "admin-123";
    private final String targetUserId = "user-456";
    private final UUID requestId = UUID.randomUUID();

    private JwtRequestPostProcessor adminJwt() {
        return jwt().jwt(jwt -> jwt
                .subject(adminId)
                .claim("realm_access", Map.of("roles", List.of("ADMIN")))
        ).authorities(List.of(new SimpleGrantedAuthority("ADMIN")));
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void suspendUser_ShouldReturnOk() throws Exception {
        Map<String, String> payload = Map.of("userId", targetUserId, "reason", "Spam");
        doNothing().when(adminService).suspendUser(adminId, targetUserId, "Spam");

        mockMvc.perform(post("/api/v1/admin/users/suspensions")
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("User suspended successfully"));
    }

    @Test
    void liftSuspension_ShouldReturnOk() throws Exception {
        Map<String, String> payload = Map.of("userId", targetUserId, "reason", "Resolved");
        doNothing().when(adminService).liftSuspension(adminId, targetUserId, "Resolved");

        mockMvc.perform(delete("/api/v1/admin/users/suspensions")
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("User suspension lifted successfully"));
    }

    @Test
    void approveSeller_ShouldReturnOk() throws Exception {
        doNothing().when(adminService).approveSeller(adminId, targetUserId);

        mockMvc.perform(post("/api/v1/admin/users/{userId}/approve-seller", targetUserId)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Seller approved successfully"));
    }

    @Test
    void getPendingRequests_ShouldReturnList() throws Exception {
        BecomeSellerResponse response = BecomeSellerResponse.builder()
                .id(requestId)
                .userId("user-1")
                .userName("testuser")
                .email("test@example.com")
                .reason("I want to sell")
                .status("PENDING")
                .createdAt(LocalDateTime.now())
                .build();
        when(sellerRequestService.getPendingRequests()).thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/admin/users")
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result[0].userId").value("user-1"));
    }

    @Test
    void approveRequest_ShouldReturnOk() throws Exception {
        doNothing().when(sellerRequestService).approveRequest(requestId, adminId);

        mockMvc.perform(post("/api/v1/admin/users/{requestId}/approve", requestId)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Request approved, user is now a seller"));
    }

    @Test
    void rejectRequest_ShouldReturnOk() throws Exception {
        String reason = "Invalid business";
        doNothing().when(sellerRequestService).rejectRequest(requestId, adminId, reason);

        mockMvc.perform(post("/api/v1/admin/users/{requestId}/reject", requestId)
                        .param("reason", reason)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Request rejected"));
    }

    @Test
    void changeUserRole_ShouldReturnOk() throws Exception {
        ChangeRoleRequest request = new ChangeRoleRequest();
        request.setRole("SELLER");

        doNothing().when(adminService).changeUserRole(adminId, targetUserId, "SELLER");

        mockMvc.perform(patch("/api/v1/admin/users/{userId}/role", targetUserId)
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Role updated successfully"));
    }

    @Test
    void deleteUser_ShouldReturnOk() throws Exception {
        doNothing().when(adminService).deleteUser(adminId, targetUserId);

        mockMvc.perform(delete("/api/v1/admin/users/{userId}", targetUserId)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("User disabled successfully"));
    }

    @Test
    void getUserById_ShouldReturnUser() throws Exception {
        AdminUserResponse userResponse = AdminUserResponse.builder()
                .id(targetUserId)
                .email("user@example.com")
                .username("testuser")
                .role("BUYER")
                .status("ACTIVE")
                .build();
        when(adminService.getUserByIdForAdmin(targetUserId)).thenReturn(userResponse);

        mockMvc.perform(get("/api/v1/admin/users/{userId}", targetUserId)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result.id").value(targetUserId));
    }

    @Test
    void suspendUser_AsNonAdmin_ShouldReturnForbidden() throws Exception {
        Map<String, String> payload = Map.of("userId", targetUserId);
        mockMvc.perform(post("/api/v1/admin/users/suspensions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isUnauthorized());
    }
}
package com.digitalasset.user_service.controller;

import com.digitalasset.user_service.dto.request.*;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.entity.UserRole;
import com.digitalasset.user_service.entity.UserStatus;
import com.digitalasset.user_service.repository.UserRepository;
import com.digitalasset.user_service.service.FileStorageService;
import com.digitalasset.user_service.service.SellerRequestService;
import com.digitalasset.user_service.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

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
public class UserControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private SellerRequestService sellerRequestService;

    @MockitoBean
    private FileStorageService fileStorageService;

    @MockitoBean
    private UserRepository userRepository;

    private Jwt mockJwt;
    private final String userId = "user-123";
    private final String email = "test@example.com";
    private final String username = "testuser";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Tạo mock Jwt
        mockJwt = mock(Jwt.class);
        when(mockJwt.getSubject()).thenReturn(userId);
        when(mockJwt.getClaim("preferred_username")).thenReturn(username);
        when(mockJwt.getClaim("email")).thenReturn(email);
        when(mockJwt.getClaim("realm_access")).thenReturn(Map.of("roles", List.of("BUYER")));
    }

    // ==================== TEST REGISTER (không cần JWT) ====================
    @Test
    void registerUser_ShouldReturnCreated() throws Exception {
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername("testuser");
        request.setEmail("test@example.com");
        request.setPassword("password123");
        request.setFirstName("Test");
        request.setLastName("User");

        doNothing().when(userService).registerUser(any(CreateUserRequest.class));

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.message").value("Profile created successfully"));
    }

    // ==================== TEST GET MY PROFILE (dùng JWT mock) ====================
    @Test
    void getMyProfile_ShouldReturnUser() throws Exception {
        User mockUser = User.builder()
                .id(userId)
                .email(email)
                .username(username)
                .firstName("Test")
                .lastName("User")
                .status(UserStatus.ACTIVE)
                .role(UserRole.BUYER)
                .createdAt(LocalDateTime.now())
                .build();

        when(userService.getUserById(eq(userId), any(Jwt.class))).thenReturn(mockUser);

        mockMvc.perform(get("/api/v1/users/me")
                        .with(jwt().jwt(mockJwt)))   // gắn JWT mock
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value(userId))
                .andExpect(jsonPath("$.result.email").value(email));
    }

    // ==================== TEST REQUEST SELLER STATUS ====================
    @Test
    void requestSellerStatus_ShouldReturnOk() throws Exception {
        BecomeSellerRequest request = new BecomeSellerRequest();
        request.setReason("I want to sell");
        request.setPhoneNumber("0123456789");
        request.setAcceptedTerms(true);
        // nếu cần bankAccount thì set
        request.setBankAccount(Map.of("bankName", "VCB", "accountNumber", "123", "accountName", "John"));

        doNothing().when(userService).requestSellerStatus(eq(userId), eq(username), eq(email), any(BecomeSellerRequest.class));

        mockMvc.perform(post("/api/v1/users/me/seller-request")
                        .with(jwt().jwt(mockJwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Seller status requested successfully"));
    }

    // ==================== TEST GET ALL USERS (ADMIN) ====================
    // Lưu ý: cần mock JWT có role ADMIN, vì vậy tạo một Jwt khác
    @Test
    @WithMockUser(username = "admin", authorities = "ADMIN")
    void getAllUsers_AsAdmin_ShouldReturnPage() throws Exception {
        Pageable pageable = PageRequest.of(0, 10);
        Page<User> emptyPage = new PageImpl<>(Collections.emptyList(), pageable, 0);
        when(userService.getAllUsers(any(), any(), any(), any(Pageable.class))).thenReturn(emptyPage);

        mockMvc.perform(get("/api/v1/users/all")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result.content").isArray());
    }

    // ==================== TEST UPDATE PROFILE ====================
    @Test
    void updateProfile_ShouldReturnUpdatedUser() throws Exception {
        UpdateUserRequest request = new UpdateUserRequest();
        request.setFirstName("UpdatedFirst");
        request.setLastName("UpdatedLast");

        UpdateUserResponse response = UpdateUserResponse.builder()
                .id(userId)
                .firstName("UpdatedFirst")
                .lastName("UpdatedLast")
                .build();

        when(userService.updateUser(eq(userId), any(UpdateUserRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/v1/users/me")
                        .with(jwt().jwt(mockJwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.firstName").value("UpdatedFirst"));
    }

    // ==================== TEST CHECK PENDING SELLER REQUEST ====================
    @Test
    void hasPendingSellerRequest_ShouldReturnTrue() throws Exception {
        when(sellerRequestService.hasPendingRequest(userId)).thenReturn(true);

        mockMvc.perform(get("/api/v1/users/me/seller-request/pending")
                        .with(jwt().jwt(mockJwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(true));
    }

    // ==================== TEST UPLOAD AVATAR ====================
    @Test
    void uploadAvatar_ShouldReturnBase64Url() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "avatar.jpg", "image/jpeg", "fake image content".getBytes());

        String expectedBase64 = "data:image/jpeg;base64,ZmFrZSBpbWFnZSBjb250ZW50";
        when(fileStorageService.saveAvatarAsBase64(any())).thenReturn(expectedBase64);

        User mockUser = User.builder().id(userId).build();
        when(userService.getUserById(eq(userId), any(Jwt.class))).thenReturn(mockUser);
        when(userRepository.save(any(User.class))).thenReturn(mockUser);

        mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(file)
                        .with(request -> {
                            request.setMethod("POST");
                            return request;
                        })
                        .with(jwt().jwt(mockJwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(expectedBase64));
    }

    // ==================== TEST DELETE AVATAR ====================
    @Test
    void deleteAvatar_ShouldReturnOk() throws Exception {
        User mockUser = User.builder().id(userId).avatar("some-avatar").build();
        when(userService.getUserById(eq(userId), any(Jwt.class))).thenReturn(mockUser);
        when(userRepository.save(any(User.class))).thenReturn(mockUser);

        mockMvc.perform(delete("/api/v1/users/me/avatar")
                        .with(jwt().jwt(mockJwt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Avatar deleted successfully"));
    }

    // ==================== TEST GET USER BY ID (PUBLIC) ====================
    @Test
    void getUserById_Public_ShouldReturnUser() throws Exception {
        User mockUser = User.builder()
                .id("user456")
                .username("publicuser")
                .email("public@example.com")
                .build();
        when(userService.getUserBasicInfo("user456")).thenReturn(mockUser);

        mockMvc.perform(get("/api/v1/users/user456"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.username").value("publicuser"));
    }
}
package com.digitalasset.user_service.service;

import com.digitalasset.user_service.dto.request.BecomeSellerRequest;
import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.entity.UserRole;
import com.digitalasset.user_service.entity.UserStatus;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import com.digitalasset.user_service.repository.UserRepository;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SellerRequestService sellerRequestService;

    @Mock
    private Keycloak keycloak;

    @Mock
    private RealmResource realmResource;

    @Mock
    private UsersResource usersResource;

    @Mock
    private UserResource userResource;

    @Mock
    private Response response;

    @Mock
    private Jwt jwt;

    @InjectMocks
    private UserService userService;

    private final String userId = "user123";
    private final String email = "test@example.com";
    private final String realm = "digital-asset";

    @BeforeEach
    void setUp() {
        // Inject realm value (simulate @Value)
        ReflectionTestUtils.setField(userService, "realm", realm);
    }

    @Test
    void registerUser_ShouldCreateKeycloakAndLocalUser() {
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername("newuser");
        request.setEmail(email);
        request.setPassword("pass");
        request.setFirstName("First");
        request.setLastName("Last");

        when(userRepository.existsByEmail(email)).thenReturn(false);
        when(keycloak.realm(realm)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.create(any(UserRepresentation.class))).thenReturn(response);
        when(response.getStatus()).thenReturn(Response.Status.CREATED.getStatusCode());
        when(response.getLocation()).thenReturn(URI.create("http://localhost/users/12345"));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        userService.registerUser(request);

        verify(usersResource).create(any(UserRepresentation.class));
        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerUser_WhenEmailExists_ShouldThrow() {
        CreateUserRequest request = new CreateUserRequest();
        request.setEmail(email);
        when(userRepository.existsByEmail(email)).thenReturn(true);
        assertThatThrownBy(() -> userService.registerUser(request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("User profile already exists");
    }

    @Test
    void updateUser_ShouldUpdateBothKeycloakAndLocal() {
        UpdateUserRequest request = new UpdateUserRequest();
        request.setFirstName("UpdatedFirst");
        request.setLastName("UpdatedLast");
        request.setPhoneNumber("123456");
        User existingUser = User.builder().id(userId).email(email).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(existingUser));
        when(keycloak.realm(realm)).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(userId)).thenReturn(userResource);
        when(userRepository.save(any(User.class))).thenReturn(existingUser);
        // Sửa: void method thì dùng doNothing()
        lenient().doNothing().when(userResource).update(any(UserRepresentation.class));

        UpdateUserResponse response = userService.updateUser(userId, request);
        assertThat(response.getFirstName()).isEqualTo("UpdatedFirst");
        assertThat(response.getLastName()).isEqualTo("UpdatedLast");
        verify(userResource).update(any(UserRepresentation.class));
    }

    @Test
    void getUserById_WhenExists_ShouldReturnUser() {
        User mockUser = User.builder().id(userId).role(UserRole.BUYER).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(mockUser));
        when(jwt.getClaim("realm_access")).thenReturn(Map.of("roles", List.of("BUYER")));
        User result = userService.getUserById(userId, jwt);
        assertThat(result).isEqualTo(mockUser);
    }

    @Test
    void getUserById_WhenNotExists_ShouldCreateFromJwt() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        when(jwt.getClaim("preferred_username")).thenReturn("jwtuser");
        when(jwt.getClaim("email")).thenReturn("jwt@ex.com");
        when(jwt.getClaim("given_name")).thenReturn("Jwt");
        when(jwt.getClaim("family_name")).thenReturn("User");
        when(jwt.getClaim("realm_access")).thenReturn(Map.of("roles", List.of("SELLER")));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
        User result = userService.getUserById(userId, jwt);
        assertThat(result.getUsername()).isEqualTo("jwtuser");
        assertThat(result.getRole()).isEqualTo(UserRole.SELLER);
    }

    @Test
    void requestSellerStatus_ShouldCallSellerRequestService() {
        User user = User.builder().id(userId).username("user").email(email).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        BecomeSellerRequest request = new BecomeSellerRequest();
        userService.requestSellerStatus(userId, "user", email, request);
        verify(sellerRequestService).createRequest(eq(userId), eq("user"), eq(email), eq(request));
    }

    @Test
    void getAllUsers_ShouldReturnPage() {
        PageRequest pageable = PageRequest.of(0, 10);
        Page<User> mockPage = new PageImpl<>(List.of(User.builder().id(userId).build()));
        when(userRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(mockPage);
        Page<User> result = userService.getAllUsers(null, null, null, pageable);
        assertThat(result.getContent()).hasSize(1);
    }

    @Test
    void getUserBasicInfo_WhenExists_ShouldReturnUser() {
        User user = User.builder().id(userId).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        User result = userService.getUserBasicInfo(userId);
        assertThat(result).isEqualTo(user);
    }

    @Test
    void getUserBasicInfo_WhenNotExists_ShouldThrow() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> userService.getUserBasicInfo(userId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.USER_NOT_EXISTED);
    }
}
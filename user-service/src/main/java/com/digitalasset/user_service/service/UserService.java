package com.digitalasset.user_service.service;

import com.digitalasset.user_service.service.AuditService;
import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.entity.UserRole;
import com.digitalasset.user_service.entity.UserStatus;
import com.digitalasset.user_service.repository.UserRepository;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.entity.User;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import com.digitalasset.user_service.repository.UserRepository;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    @Value("${keycloak.realm}")
    private String realm;

    private final Keycloak keycloak;
    private final UserRepository UserRepository;

    @Transactional
    public void registerUser(CreateUserRequest request) {

        if(UserRepository.existsByEmail(request.getEmail())){
            log.error("User profile already exists");
            throw new RuntimeException("User profile already exists");
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .build();

        try {
            UserRepresentation representation = new UserRepresentation();
            representation.setUsername(request.getUsername());
            representation.setEmail(request.getEmail());
            representation.setFirstName(request.getFirstName());
            representation.setLastName(request.getLastName());
            representation.setEnabled(true);
            representation.setEmailVerified(true);

            CredentialRepresentation credential = new CredentialRepresentation();
            credential.setType(CredentialRepresentation.PASSWORD);
            credential.setValue(request.getPassword());
            credential.setTemporary(false);

            representation.setCredentials(List.of(credential));

            Response response = keycloak.realm(realm).users().create(representation);

            if (response.getStatus() != Response.Status.CREATED.getStatusCode()) {
                String errorBody = response.readEntity(String.class);
                log.error("Keycloak create user failed. Status: {}, Body: {}",
                        response.getStatus(), errorBody);

                throw new RuntimeException("Keycloak error: " + errorBody);
            }

            String userId = extractUserId(response);
            user.setId(userId);

            UserRepository.save(user);
            log.info("User profile created successfully");

        }catch (Exception e){
            log.error("Error creating user profile", e);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    @Transactional
    public UpdateUserResponse updateUser(String userId, UpdateUserRequest request) {

        User user = UserRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.PROFILE_NOT_FOUND));

        try {
            UserRepresentation representation = new UserRepresentation();

            Optional.ofNullable(request.getUsername()).ifPresent(representation::setUsername);
            Optional.ofNullable(request.getEmail()).ifPresent(representation::setEmail);
            Optional.ofNullable(request.getFirstName()).ifPresent(representation::setFirstName);
            Optional.ofNullable(request.getLastName()).ifPresent(representation::setLastName);

            keycloak.realm(realm).users().get(user.getId()).update(representation);

            Optional.ofNullable(request.getUsername()).ifPresent(user::setUsername);
            Optional.ofNullable(request.getEmail()).ifPresent(user::setEmail);
            Optional.ofNullable(request.getFirstName()).ifPresent(user::setFirstName);
            Optional.ofNullable(request.getLastName()).ifPresent(user::setLastName);

            Optional.ofNullable(request.getBirthDate()).ifPresent(user::setBirthDate);
            Optional.ofNullable(request.getPhoneNumber()).ifPresent(user::setPhoneNumber);
            Optional.ofNullable(request.getBio()).ifPresent(user::setBio);

            UserRepository.save(user);

        } catch (DataIntegrityViolationException e) {
            throw new AppException(ErrorCode.EMAIL_EXISTED);
        }

        return UpdateUserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .phoneNumber(user.getPhoneNumber())
                .bio(user.getBio())
                .birthDate(user.getBirthDate())
                .build();
    }

    public User getUserById(String id, Jwt jwt) {
        UserRole currentRole = extractRoleFromJwt(jwt);

        return UserRepository.findById(id)
                .map(user -> {
                    if (user.getRole() != currentRole) {
                        user.setRole(currentRole);
                        return UserRepository.save(user);
                    }
                    return user;
                })
                .orElseGet(() -> {
                    User newUser = User.builder()
                            .id(id)
                            .username(jwt.getClaim("preferred_username"))
                            .email(jwt.getClaim("email"))
                            .firstName(jwt.getClaim("given_name"))
                            .lastName(jwt.getClaim("family_name"))
                            .status(UserStatus.ACTIVE)
                            .role(currentRole)
                            .build();

                    return UserRepository.save(newUser);
                });
    }

    private final SellerRequestService sellerRequestService;

    @Transactional
    public void requestSellerStatus(String userId, String username, String email, String reason) {
        User user = UserRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));
        sellerRequestService.createRequest(userId, user.getUsername(), user.getEmail(), reason);
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    public List<User> getAllProfiles() {
        return UserRepository.findAll();
    }

    private String extractUserId(Response response) {
        URI location = response.getLocation();
        String path = location.getPath();

        return path.substring(path.lastIndexOf("/") + 1);
    }

    private UserRole extractRoleFromJwt(Jwt jwt) {
        var realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> map) {
            var roles = (List<String>) map.get("roles");

            if (roles.contains("ADMIN")) {
                return UserRole.ADMIN;
            }
            if (roles.contains("SELLER")) {
                return UserRole.SELLER;
            }
        }
        return UserRole.BUYER;
    }
}

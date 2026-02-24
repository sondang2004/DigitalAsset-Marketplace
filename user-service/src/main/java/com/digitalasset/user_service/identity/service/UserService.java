package com.digitalasset.user_service.identity.service;

import com.digitalasset.user_service.audit.service.AuditService;
import com.digitalasset.user_service.dto.request.CreateUserRequest;
import com.digitalasset.user_service.dto.request.UpdateUserRequest;
import com.digitalasset.user_service.dto.response.UpdateUserResponse;
import com.digitalasset.user_service.exception.AppException;
import com.digitalasset.user_service.exception.ErrorCode;
import com.digitalasset.user_service.identity.entity.User;
import com.digitalasset.user_service.identity.entity.UserRole;
import com.digitalasset.user_service.identity.entity.UserStatus;
import com.digitalasset.user_service.identity.repository.UserRepository;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public void registerUser(CreateUserRequest request) {
        if(userRepository.existsByEmail(request.getEmail())){
            log.error("User profile already exists");
            throw new RuntimeException("User profile already exists");
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .status(UserStatus.ACTIVE)
                .role(UserRole.BUYER)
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

            userRepository.save(user);
            auditService.logEvent(userId, "REGISTER", request.getEmail(), Map.of("email", request.getEmail()));
            log.info("User profile created successfully");

        } catch (Exception e){
            log.error("Error creating user profile", e);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR);
        }
    }

    public User getUserById(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.PROFILE_NOT_FOUND));
    }

    @Transactional
    public UpdateUserResponse updateUser(String userId, UpdateUserRequest request) {
        User user = getUserById(userId);

        try {
            UserRepresentation representation = new UserRepresentation();
            Optional.ofNullable(request.getUsername()).ifPresent(representation::setUsername);
            Optional.ofNullable(request.getEmail()).ifPresent(representation::setEmail);
            Optional.ofNullable(request.getFirstName()).ifPresent(representation::setFirstName);
            Optional.ofNullable(request.getLastName()).ifPresent(representation::setLastName);

            keycloak.realm(realm).users().get(user.getId()).update(representation);

            user.setUsername(request.getUsername());
            user.setEmail(request.getEmail());
            user.setFirstName(request.getFirstName());
            user.setLastName(request.getLastName());

            userRepository.save(user);
            auditService.logEvent(userId, "UPDATE_PROFILE", "internal", Map.of("username", request.getUsername()));
        } catch (WebApplicationException e){
            UserRepresentation rollback = new UserRepresentation();
            rollback.setEmail(user.getEmail());
            rollback.setFirstName(user.getFirstName());
            rollback.setLastName(user.getLastName());
            keycloak.realm(realm).users().get(userId).update(rollback);
            log.info("Successfully rolled back Keycloak changes");
        } catch (DataIntegrityViolationException exception) {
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

    @Transactional
    public void requestSeller(String userId) {
        User user = getUserById(userId);
        if (user.getRole() == UserRole.SELLER) {
            throw new RuntimeException("User is already a seller");
        }
        if (user.getStatus() == UserStatus.PENDING_SELLER) {
            throw new RuntimeException("Seller request already pending");
        }
        user.setStatus(UserStatus.PENDING_SELLER);
        userRepository.save(user);
        
        auditService.logEvent(userId, "REQUEST_SELLER", "internal", Map.of("status", "PENDING_SELLER"));
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    public List<User> getAllProfiles() {
        return userRepository.findAll();
    }

    private String extractUserId(Response response) {
        URI location = response.getLocation();
        String path = location.getPath();
        return path.substring(path.lastIndexOf("/") + 1);
    }
}

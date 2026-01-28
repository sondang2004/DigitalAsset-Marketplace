package com.digitalasset.auth_service.service;

import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class KeycloakService {
    private final Keycloak keycloak;

    @Value("${keycloak.realm}")
    private String realm;

    public String createUserInKeycloak(String username, String email, String password,
                                       String fullName, Set<String> roles) {
        try {
            log.info("Creating user in Keycloak: {}", email);

            UserRepresentation user = new UserRepresentation();
            user.setUsername(username);
            user.setEmail(email);
            user.setEmailVerified(false);
            user.setEnabled(true);

            user.setFirstName(fullName);
            user.setLastName("");

            CredentialRepresentation credential = new CredentialRepresentation();
            credential.setType(CredentialRepresentation.PASSWORD);
            credential.setValue(password);
            credential.setTemporary(false);
            user.setCredentials(Arrays.asList(credential));

            UsersResource usersResource = keycloak.realm(realm).users();
            Response response = usersResource.create(user);

            if (response.getStatus() == 201) {
                String location = response.getLocation().getPath();
                String userId = location.substring(location.lastIndexOf('/') + 1);

                log.info("User created in Keycloak with ID: {}", userId);

                // Assign roles to user
                assignRolesToUser(userId, roles);

                return userId;
            } else {
                String error = response.readEntity(String.class);
                log.error("Failed to create user in Keycloak. Status: {}, Error: {}",
                        response.getStatus(), error);
                throw new RuntimeException("Failed to create user in Keycloak: " + error);
            }

        } catch (Exception e) {
            log.error("Error creating user in Keycloak: {}", e.getMessage(), e);
            throw new RuntimeException("Keycloak user creation failed", e);
        }
    }

    private void assignRolesToUser(String keycloakUserId, Set<String> roles) {
        try {
            RealmResource realmResource = keycloak.realm(realm);
            UserResource userResource = realmResource.users().get(keycloakUserId);

            // Get available realm roles
            List<RoleRepresentation> availableRoles =
                    realmResource.roles().list();

            // Filter roles to assign
            List<org.keycloak.representations.idm.RoleRepresentation> rolesToAdd =
                    availableRoles.stream()
                            .filter(role -> roles.contains(role.getName()))
                            .toList();

            if (!rolesToAdd.isEmpty()) {
                userResource.roles().realmLevel().add(rolesToAdd);
                log.info("Assigned roles {} to user {}", roles, keycloakUserId);
            }

        } catch (Exception e) {
            log.warn("Failed to assign roles to user {}: {}", keycloakUserId, e.getMessage());
        }
    }

    public Optional<String> findUserInKeycloakByEmail(String email) {
        try {
            UsersResource usersResource = keycloak.realm(realm).users();
            List<UserRepresentation> users = usersResource.searchByEmail(email, true);

            if (users != null && !users.isEmpty()) {
                return Optional.of(users.get(0).getId());
            }

            return Optional.empty();

        } catch (Exception e) {
            log.error("Error finding user in Keycloak by email: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public boolean deleteUserFromKeycloak(String keycloakUserId) {
        try {
            Response response = keycloak.realm(realm).users().delete(keycloakUserId);
            boolean success = response.getStatus() == 204;

            if (success) {
                log.info("User deleted from Keycloak: {}", keycloakUserId);
            } else {
                log.warn("Failed to delete user from Keycloak. Status: {}", response.getStatus());
            }

            return success;

        } catch (Exception e) {
            log.error("Error deleting user from Keycloak: {}", e.getMessage());
            return false;
        }
    }

    public boolean disableUserInKeycloak(String keycloakUserId) {
        try {
            UserResource userResource = keycloak.realm(realm).users().get(keycloakUserId);
            UserRepresentation user = userResource.toRepresentation();
            user.setEnabled(false);
            userResource.update(user);

            log.info("User disabled in Keycloak: {}", keycloakUserId);
            return true;

        } catch (Exception e) {
            log.error("Error disabling user in Keycloak: {}", e.getMessage());
            return false;
        }
    }
}

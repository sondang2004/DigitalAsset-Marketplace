package com.digitalasset.auth_service.service.impl;

import com.digitalasset.auth_service.model.UpdateUserRequest;
import com.digitalasset.auth_service.service.KeycloakUserService;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class KeycloakUserServiceImpl implements KeycloakUserService {

    private final Keycloak keycloak;

    private RealmResource realm() {
        return keycloak.realm("digital-asset");
    }
    private Map<String, Object> toUserMap(UserRepresentation user) {
        return Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "email", user.getEmail(),
                "firstName", user.getFirstName(),
                "lastName", user.getLastName(),
                "enabled", user.isEnabled()
        );
    }

    // ===== CREATE =====
    @Override
    public UUID createUser(String username, String email) {
        UserRepresentation user = new UserRepresentation();
        user.setUsername(username);
        user.setEmail(email);
        user.setEnabled(true);

        Response res = realm().users().create(user);

        if (res.getStatus() != Response.Status.CREATED.getStatusCode()) {
            throw new IllegalStateException(
                    "Create user failed, status: " + res.getStatus()
            );
        }

        String id = res.getLocation().getPath().replaceAll(".*/", "");
        return UUID.fromString(id);
    }

    // ===== READ: one =====
    @Override
    public Map<String, Object> getUserById(UUID userId) {
        UserRepresentation user = realm()
                .users()
                .get(userId.toString())
                .toRepresentation();

        return toUserMap(user);
    }


    // ===== READ: list =====
    @Override
    public List<Map<String, Object>> getUsers() {
        return realm()
                .users()
                .list()
                .stream()
                .map(this::toUserMap)
                .toList();
    }


    // ===== UPDATE =====
    @Override
    public void updateUser(UUID userId, UpdateUserRequest req) {
        UserResource userResource = realm()
                .users()
                .get(userId.toString());

        UserRepresentation user = userResource.toRepresentation();

        if (req.getFirstName() != null) {
            user.setFirstName(req.getFirstName());
        }
        if (req.getLastName() != null) {
            user.setLastName(req.getLastName());
        }
        if (req.getEmail() != null) {
            user.setEmail(req.getEmail());
        }

        userResource.update(user);

        // update role nếu có
        if (req.getRole() != null) {
            updateRealmRole(userId, req.getRole());
        }
    }

    // ===== ROLE =====
    @Override
    public void assignRole(UUID userId, String roleName) {
        RoleRepresentation role =
                realm()
                        .roles()
                        .get(roleName)
                        .toRepresentation();

        realm()
                .users()
                .get(userId.toString())
                .roles()
                .realmLevel()
                .add(List.of(role));
    }

    // ===== helper: replace role =====
    private void updateRealmRole(UUID userId, String newRole) {
        UserResource user = realm().users().get(userId.toString());

        // remove all current realm roles
        List<RoleRepresentation> currentRoles =
                user.roles().realmLevel().listAll();

        user.roles().realmLevel().remove(currentRoles);

        // add new role
        assignRole(userId, newRole);
    }
}

package com.digitalasset.user_service.service;

import com.digitalasset.user_service.config.KeycloakConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class KeycloakAdminService {
    private final Keycloak keycloak;
    private final KeycloakConfig keycloakConfig;

    public void addRoleToUser(String userId, String roleName){
        try {
            RoleRepresentation role = keycloak.realm(keycloakConfig.getRealm())
                    .roles()
                    .get(roleName)
                    .toRepresentation();

            UserResource userResource = keycloak.realm(keycloakConfig.getRealm())
                    .users().get(userId);
            userResource.roles().realmLevel().add(Collections.singletonList(role));

        } catch (Exception e) {
            log.error("Failed to add role to user", e);
            throw new RuntimeException("Failed to add role via Keycloak", e);
        }
    }

    public boolean userHasRole(String userId, String roleName){
        try {
            RealmResource realmResource = keycloak.realm(keycloakConfig.getRealm());
            var roles = realmResource.users().get(userId).roles().realmLevel().listAll();
            return roles.stream().anyMatch(role -> role.getName().equals(roleName));
        } catch (Exception e) {
            log.error("Failed to check if user has role", e);
            throw new RuntimeException("Failed to check if user has role", e);
        }
    }

    public void updateUserRole(String userId, String newRoleName){
        try {
            RealmResource realmResource = keycloak.realm(keycloakConfig.getRealm());
            UserResource userResource = realmResource.users().get(userId);

            // Các role được phép quản lý
            List<String> managedRoles = List.of("BUYER", "SELLER", "ADMIN");

            // Lấy danh sách role hiện tại của user
            List<RoleRepresentation> currentRoles = userResource.roles().realmLevel().listAll();

            // Xóa các role thuộc managedRoles
            List<RoleRepresentation> toRemove = currentRoles.stream()
                    .filter(r -> managedRoles.contains(r.getName()))
                    .collect(Collectors.toList());
            if (!toRemove.isEmpty()) {
                userResource.roles().realmLevel().remove(toRemove);
            }

            // Thêm role mới
            RoleRepresentation newRole = realmResource.roles().get(newRoleName).toRepresentation();
            userResource.roles().realmLevel().add(List.of(newRole));

            log.info("Updated role for user {} to {}", userId, newRoleName);
        } catch (Exception e) {
            log.error("Failed to update role for user {}", userId, e);
            throw new RuntimeException("Failed to update user role", e);
        }
    }

    public void disableUser(String userId) {
        try {
            UserResource userResource = keycloak.realm(keycloakConfig.getRealm()).users().get(userId);
            UserRepresentation rep = userResource.toRepresentation();
            rep.setEnabled(false);
            userResource.update(rep);
            log.info("Disabled user: {}", userId);
        } catch (Exception e) {
            log.error("Failed to disable user: {}", userId, e);
            throw new RuntimeException("Cannot disable user account", e);
        }
    }
    public void enableUser(String userId) {
        try {
            UserResource userResource = keycloak.realm(keycloakConfig.getRealm()).users().get(userId);
            UserRepresentation rep = userResource.toRepresentation();
            rep.setEnabled(true);
            userResource.update(rep);
            log.info("Enabled user: {}", userId);
        } catch (Exception e) {
            log.error("Failed to enable user: {}", userId, e);
            throw new RuntimeException("Cannot enable user account", e);
        }
    }
}

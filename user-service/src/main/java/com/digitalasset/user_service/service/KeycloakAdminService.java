package com.digitalasset.user_service.service;

import com.digitalasset.user_service.config.KeycloakConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.RoleRepresentation;
import org.springframework.stereotype.Service;

import java.util.Collections;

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
}

package com.digitalasset.user_service.service;

import com.digitalasset.user_service.config.KeycloakConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.*;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KeycloakAdminServiceTest {

    @Mock
    private Keycloak keycloak;

    @Mock
    private KeycloakConfig keycloakConfig;

    @InjectMocks
    private KeycloakAdminService keycloakAdminService;

    @Mock
    private RealmResource realmResource;
    @Mock
    private RolesResource rolesResource;
    @Mock
    private RoleResource roleResource;
    @Mock
    private RoleRepresentation roleRepresentation;
    @Mock
    private UsersResource usersResource;
    @Mock
    private UserResource userResource;
    @Mock
    private RoleMappingResource roleMappingResource;
    @Mock
    private RoleScopeResource roleScopeResource;   // <-- thêm mock này
    @Mock
    private UserRepresentation userRepresentation;

    @BeforeEach
    void setUp() {
        when(keycloakConfig.getRealm()).thenReturn("test-realm");
        when(keycloak.realm("test-realm")).thenReturn(realmResource);
    }

    @Test
    void addRoleToUser_ShouldSucceed() {
        String userId = "user123";
        String roleName = "SELLER";

        when(realmResource.roles()).thenReturn(rolesResource);
        when(rolesResource.get(roleName)).thenReturn(roleResource);
        when(roleResource.toRepresentation()).thenReturn(roleRepresentation);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(userId)).thenReturn(userResource);
        when(userResource.roles()).thenReturn(roleMappingResource);
        when(roleMappingResource.realmLevel()).thenReturn(roleScopeResource); // mock realmLevel()

        keycloakAdminService.addRoleToUser(userId, roleName);

        verify(roleScopeResource).add(Collections.singletonList(roleRepresentation));
    }

    @Test
    void addRoleToUser_WhenException_ShouldThrowRuntime() {
        when(realmResource.roles()).thenThrow(new RuntimeException("Keycloak error"));
        assertThatThrownBy(() -> keycloakAdminService.addRoleToUser("user", "role"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to add role via Keycloak");
    }

    @Test
    void userHasRole_WhenHasRole_ShouldReturnTrue() {
        String userId = "user123";
        String roleName = "SELLER";
        RoleRepresentation role = mock(RoleRepresentation.class);
        when(role.getName()).thenReturn(roleName);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(userId)).thenReturn(userResource);
        when(userResource.roles()).thenReturn(roleMappingResource);
        when(roleMappingResource.realmLevel()).thenReturn(roleScopeResource);
        when(roleScopeResource.listAll()).thenReturn(List.of(role));

        boolean result = keycloakAdminService.userHasRole(userId, roleName);
        assertThat(result).isTrue();
    }

    @Test
    void userHasRole_WhenNotHasRole_ShouldReturnFalse() {
        String userId = "user123";
        RoleRepresentation role = mock(RoleRepresentation.class);
        when(role.getName()).thenReturn("BUYER");
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(userId)).thenReturn(userResource);
        when(userResource.roles()).thenReturn(roleMappingResource);
        when(roleMappingResource.realmLevel()).thenReturn(roleScopeResource);
        when(roleScopeResource.listAll()).thenReturn(List.of(role));

        boolean result = keycloakAdminService.userHasRole(userId, "ADMIN");
        assertThat(result).isFalse();
    }

    @Test
    void updateUserRole_ShouldRemoveOldAndAddNew() {
        String userId = "user123";
        String newRoleName = "SELLER";
        RoleRepresentation oldRole = mock(RoleRepresentation.class);
        when(oldRole.getName()).thenReturn("BUYER");
        RoleRepresentation newRole = mock(RoleRepresentation.class);
        when(realmResource.roles()).thenReturn(rolesResource);
        when(rolesResource.get(newRoleName)).thenReturn(roleResource);
        when(roleResource.toRepresentation()).thenReturn(newRole);
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(userId)).thenReturn(userResource);
        when(userResource.roles()).thenReturn(roleMappingResource);
        when(roleMappingResource.realmLevel()).thenReturn(roleScopeResource);
        when(roleScopeResource.listAll()).thenReturn(List.of(oldRole));

        keycloakAdminService.updateUserRole(userId, newRoleName);

        verify(roleScopeResource).remove(List.of(oldRole));
        verify(roleScopeResource).add(List.of(newRole));
    }

    @Test
    void disableUser_ShouldSetEnabledFalse() {
        String userId = "user123";
        when(realmResource.users()).thenReturn(usersResource);
        when(usersResource.get(userId)).thenReturn(userResource);
        when(userResource.toRepresentation()).thenReturn(userRepresentation);

        keycloakAdminService.disableUser(userId);

        verify(userRepresentation).setEnabled(false);
        verify(userResource).update(userRepresentation);
    }
}
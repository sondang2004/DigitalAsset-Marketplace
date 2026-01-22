package com.digitalasset.auth_service.service;

import com.digitalasset.auth_service.model.UpdateUserRequest;
import org.keycloak.representations.idm.UserRepresentation;

import java.util.List;
import java.util.Map;
import java.util.UUID;
public interface KeycloakUserService {

    UUID createUser(String username, String email);

    List<Map<String, Object>> getUsers();

    Map<String, Object> getUserById(UUID userId);

    void assignRole(UUID userId, String roleName);

    void updateUser(UUID userId, UpdateUserRequest request);
}


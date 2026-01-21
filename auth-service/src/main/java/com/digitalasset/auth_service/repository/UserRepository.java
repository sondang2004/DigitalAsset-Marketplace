package com.digitalasset.auth_service.repository;

import com.digitalasset.auth_service.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User,String> {
    Optional<User> findByEmail(String email);
    Optional<User> findByUsername(String username);
    Optional<User> findByKeycloakId(String keycloakId);

    Boolean existsByEmail(String email);
    Boolean existsByUsername(String username);
    Boolean existsByKeycloakId(String keycloakId);

    List<User> findByStatus(User.UserStatus status);
    List<User> findByEmailVerified(Boolean emailVerified);

    List<User> findByRolesContaining(String role);
}

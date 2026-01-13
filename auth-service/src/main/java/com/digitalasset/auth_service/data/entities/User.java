package com.digitalasset.auth_service.data.entities;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue
    private UUID uuid;

    @Column(unique = true, nullable = false)
    private String keycloakId;

    private String username;
    private String email;
    private String status;
}

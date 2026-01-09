package com.digitalasset.auth_service.data.entities;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue
    private Long id;

    @Column(unique = true, nullable = false)
    private String keycloakId;

    private String username;
    private String email;
    private String status;
}

package com.digitalasset.auth_service.model;
import lombok.Data;

@Data
public class UpdateUserResponse {
    private String firstName;
    private String lastName;
    private String email;
    private String role; // USER | ADMIN | SELLER
}


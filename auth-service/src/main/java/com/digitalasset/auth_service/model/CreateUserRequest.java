package com.digitalasset.auth_service.model;

import lombok.Data;
@Data
public class CreateUserRequest {
    private String username;
    private String email;
    private String password;

}

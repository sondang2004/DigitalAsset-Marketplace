package com.digitalasset.auth_service.model;

import lombok.Data;
@Data
public class CreateUserResponse {
    private String id;
    private String username;
    private String email;

}

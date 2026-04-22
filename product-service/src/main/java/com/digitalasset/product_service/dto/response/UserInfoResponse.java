package com.digitalasset.product_service.dto.response;

import lombok.Data;

import java.util.UUID;

@Data
public class UserInfoResponse {
    private UUID id;
    private String username;
    private String firstName;
    private String lastName;
    private String email;
    private String avatar;
    private String role;
    private String status;
}

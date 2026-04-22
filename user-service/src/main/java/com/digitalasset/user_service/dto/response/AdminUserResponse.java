package com.digitalasset.user_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AdminUserResponse {
    private String id;
    private String email;
    private String username;
    private String firstName;
    private String lastName;
    private String avatar;
    private String status;
    private String role;
    private String phoneNumber;
    private String bio;
    private LocalDateTime createdAt;
}

package com.digitalasset.user_service.dto.request;

import lombok.Getter;

import java.time.LocalDate;

@Getter
public class UpdateUserRequest {
    private String username;
    private String email;
    private String firstName;
    private String lastName;
    private LocalDate birthDate;
    private String phoneNumber;
    private String bio;
}

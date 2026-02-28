package com.digitalasset.cart_service.dto.request;

import lombok.Getter;

@Getter
public class UpdateUserRequest {
    private String username;
    private String email;
    private String firstName;
    private String lastName;
}

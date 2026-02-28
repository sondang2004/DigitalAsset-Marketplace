package com.digitalasset.download_service.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "User registration request")
public class RegisterRequest {
    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$",
            message = "Username can only contain letters, numbers, and underscores")
    @Schema(
            description = "Unique username",
            example = "Quin Bui",
            minLength = 3,
            maxLength = 50
    )
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Email should be valid")
    @Schema(
            description = "Email address",
            example = "quin@gmail.com",
            format = "email"
    )
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    @Schema(
            description = "Password",
            example = "quinquin123",
            minLength = 8
    )
    private String password;

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100, message = "Full name must be 2-100 characters")
    @Schema(
            description = "Full name",
            example = "Bui Quynh"
    )
    private String fullName;

    @Pattern(regexp = "^[0-9]{10,15}$",
            message = "Phone number must be 10-15 digits")
    @Schema(
            description = "Phone number",
            example = "0839949437",
            nullable = true
    )
    private String phoneNumber;

    @Schema(
            description = "Avatar URL",
            example = "https://example.com/avatar.jpg",
            nullable = true
    )
    private String avatarUrl;

    @Builder.Default
    @Schema(
            description = "User roles",
            example = "[\"BUYER\"]",
            defaultValue = "[\"BUYER\"]"
    )
    private Set<String> roles = Set.of("BUYER");

    private Boolean sendVerificationEmail = true;
}

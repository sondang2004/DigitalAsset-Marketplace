package com.digitalasset.user_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;

@Data
public class BecomeSellerRequest {
    @NotBlank(message = "Reason is required")
    @Size(max = 1000, message = "Reason cannot exceed 1000 characters")
    private String reason;

    @NotBlank(message = "Phone number is required")
    @Size(min = 10, max = 15, message = "Phone number must be 10-15 digits")
    private String phoneNumber;

    @Size(max = 255)
    private String businessName; // optional

    @NotNull(message = "Bank account info is required")
    private Map<String, String> bankAccount; // keys: bankName, accountNumber, accountName

    @NotNull(message = "You must accept the seller terms")
    private Boolean acceptedTerms;
}

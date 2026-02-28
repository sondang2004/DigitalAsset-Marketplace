package com.digitalasset.product_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RejectProductRequest {
    
    @NotBlank(message = "Rejection reason is mandatory")
    @Size(min = 20, message = "Reason must be at least 20 characters long")
    private String reason;
}

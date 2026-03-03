package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.ValidationReport;

public interface ValidateCartUseCase {
    ValidationReport validateCart(String userId);
}

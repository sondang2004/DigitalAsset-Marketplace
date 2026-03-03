package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.CheckoutPayload;

public interface CheckoutUseCase {
    CheckoutPayload proceedToCheckout(String userId);
}

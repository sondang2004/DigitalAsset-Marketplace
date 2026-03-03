package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.CartResponse;

public interface RefreshCartUseCase {
    CartResponse refresh(String userId);
}

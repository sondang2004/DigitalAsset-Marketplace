package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.CartResponse;

import java.util.UUID;

public interface UpdateQuantityUseCase {
    CartResponse updateQuantity(String userId, UUID productId, int quantity);
}

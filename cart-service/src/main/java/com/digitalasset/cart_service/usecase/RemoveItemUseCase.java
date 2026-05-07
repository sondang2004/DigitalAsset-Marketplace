package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.CartResponse;

import java.util.List;
import java.util.UUID;

public interface RemoveItemUseCase {
    CartResponse removeItem(String userId, UUID productId);
    CartResponse removeItems(String userId, List<UUID> productIds);
}

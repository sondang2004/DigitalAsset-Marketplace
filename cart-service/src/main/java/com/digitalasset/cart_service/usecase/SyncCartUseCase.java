package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.CartResponse;
import com.digitalasset.cart_service.dto.request.SyncCartPayload;

public interface SyncCartUseCase {
    CartResponse syncGuestCart(String userId, SyncCartPayload payload);
}

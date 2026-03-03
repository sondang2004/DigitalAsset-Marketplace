package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.CartResponse;

public interface RemoveCouponUseCase {
    CartResponse remove(String userId);
}

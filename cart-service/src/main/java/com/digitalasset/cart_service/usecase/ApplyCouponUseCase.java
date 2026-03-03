package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.CartResponse;

public interface ApplyCouponUseCase {
    CartResponse apply(String userId, String couponCode);
}

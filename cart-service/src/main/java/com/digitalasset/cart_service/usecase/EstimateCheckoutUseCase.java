package com.digitalasset.cart_service.usecase;

import com.digitalasset.cart_service.dto.response.CartEstimateResponse;

public interface EstimateCheckoutUseCase {
    CartEstimateResponse estimate(String userId);
}

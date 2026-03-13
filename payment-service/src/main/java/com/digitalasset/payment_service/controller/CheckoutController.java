package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.OrderResponse;
import com.digitalasset.payment_service.service.CheckoutService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments/checkout")
@RequiredArgsConstructor
public class CheckoutController {

    private final CheckoutService checkoutService;

    @PostMapping
    public ApiResponse<OrderResponse> processCheckout(
            @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
//        String token = "Bearer " + jwt.getTokenValue();
        OrderResponse response = checkoutService.processCheckout(userId);
        return ApiResponse.<OrderResponse>builder()
                .code(200)
                .message("Checkout processed successfully")
                .result(response)
                .build();
    }
}

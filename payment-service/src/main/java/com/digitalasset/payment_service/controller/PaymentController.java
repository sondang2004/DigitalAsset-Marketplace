package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.request.CreatePaymentRequest;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.PaymentIntentResponse;
import com.digitalasset.payment_service.service.StripeIntegrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments/stripe")
@RequiredArgsConstructor
public class PaymentController {

    private final StripeIntegrationService stripeIntegrationService;

    @PostMapping
    public ApiResponse<PaymentIntentResponse> createPaymentIntent(@Valid @RequestBody CreatePaymentRequest request) {
        PaymentIntentResponse response = stripeIntegrationService.createPaymentIntent(request.getOrderId());
        return ApiResponse.<PaymentIntentResponse>builder()
                .code(200)
                .message("Payment intent created successfully")
                .result(response)
                .build();
    }
}

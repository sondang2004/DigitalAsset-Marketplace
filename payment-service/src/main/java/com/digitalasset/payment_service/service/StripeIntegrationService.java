package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.Payment;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.domain.enums.PaymentProvider;
import com.digitalasset.payment_service.domain.enums.PaymentStatus;
import com.digitalasset.payment_service.dto.response.PaymentIntentResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.PaymentRepository;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.param.PaymentIntentCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StripeIntegrationService {

    @Value("${stripe.secret-key}")
    private String secretKey;

    @Value("${stripe.publishable-key}")
    private String publishableKey;

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;

    @PostConstruct
    public void init() {
        Stripe.apiKey = secretKey;
    }

    @Transactional
    public PaymentIntentResponse createPaymentIntent(UUID orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Order is not in PENDING state");
        }

        Payment existingPayment = paymentRepository.findByOrderId(orderId).orElse(null);

        if (existingPayment != null) {
            try {
                // 👉 Lấy lại PaymentIntent từ Stripe
                PaymentIntent existingIntent =
                        PaymentIntent.retrieve(existingPayment.getProviderTransactionId());

                return PaymentIntentResponse.builder()
                        .clientSecret(existingIntent.getClientSecret())
                        .publicKey(publishableKey)
                        .build();

            } catch (StripeException e) {
                throw new RuntimeException("Failed to retrieve existing PaymentIntent", e);
            }
        }

        long amountInCents = order.getTotalAmount()
                .multiply(new BigDecimal("100"))
                .longValue();

        try {
            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                    .setAmount(amountInCents)
                    .setCurrency("usd")
                    .setAutomaticPaymentMethods(
                            PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                    .setEnabled(true)
                                    .build()
                    )
                    .putMetadata("orderId", order.getId().toString())
                    .build();

            PaymentIntent paymentIntent = PaymentIntent.create(params);

            Payment payment = Payment.builder()
                    .order(order)
                    .provider(PaymentProvider.STRIPE)
                    .providerTransactionId(paymentIntent.getId())
                    .amount(order.getTotalAmount())
                    .status(PaymentStatus.PENDING)
                    .build();

            paymentRepository.save(payment);

            return PaymentIntentResponse.builder()
                    .clientSecret(paymentIntent.getClientSecret())
                    .publicKey(publishableKey)
                    .build();

        } catch (StripeException e) {
            throw new RuntimeException("Error communicating with Stripe: " + e.getMessage(), e);
        }
    }
}

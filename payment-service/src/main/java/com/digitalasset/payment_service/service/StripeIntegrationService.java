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
import com.stripe.model.Refund;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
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
    public synchronized PaymentIntentResponse createPaymentIntent(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Order is not in PENDING state");
        }

        Optional<Payment> existingPaymentOpt = paymentRepository.findByOrderId(orderId);
        if (existingPaymentOpt.isPresent()) {
            Payment existingPayment = existingPaymentOpt.get();
            if (existingPayment.getStatus() == PaymentStatus.PENDING || existingPayment.getStatus() == PaymentStatus.SUCCESS) {
                try {
                    PaymentIntent existingIntent = PaymentIntent.retrieve(existingPayment.getProviderTransactionId());
                    return PaymentIntentResponse.builder()
                            .clientSecret(existingIntent.getClientSecret())
                            .publicKey(publishableKey)
                            .build();
                } catch (StripeException e) {
                    // Xóa bản ghi payment không còn hợp lệ
                    log.error("Failed to retrieve existing PaymentIntent, deleting payment record", e);
                    paymentRepository.delete(existingPayment);
                    // Tiếp tục xuống dưới để tạo mới
                }
            } else {
                throw new IllegalStateException("Order has a failed payment. Please contact support.");
            }
        }

        long amount = order.getTotalAmount().longValue();
        try {
            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                    .setAmount(amount)
                    .setCurrency("vnd")
                    .setAutomaticPaymentMethods(
                            PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                    .setEnabled(true)
                                    .build())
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

    public void refundPayment(String paymentIntentId, BigDecimal amount, String reason) {
        try {
            RefundCreateParams params = RefundCreateParams.builder()
                    .setPaymentIntent(paymentIntentId)
                    .setAmount(amount.longValue()) // VND không có phần lẻ
                    .setReason(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                    .setMetadata(Map.of("reason", reason != null ? reason : "No reason provided"))
                    .build();

            Refund refund = Refund.create(params);
            log.info("Stripe refund successful: refundId={}, paymentIntentId={}, amount={}",
                    refund.getId(), paymentIntentId, amount);
        } catch (StripeException e) {
            log.error("Stripe refund failed for paymentIntentId={}: {}", paymentIntentId, e.getMessage());
            throw new RuntimeException("Stripe refund failed: " + e.getMessage(), e);
        }
    }
}

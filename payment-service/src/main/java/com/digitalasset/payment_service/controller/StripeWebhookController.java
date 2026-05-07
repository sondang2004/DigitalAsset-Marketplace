package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.client.CartServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.entity.Payment;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.domain.enums.PaymentStatus;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.PaymentRepository;
import com.digitalasset.payment_service.service.LicenseGeneratorService;
import com.digitalasset.payment_service.service.RevenueDistributionService;
import com.digitalasset.payment_service.service.SellerStatsUpdateService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.digitalasset.payment_service.service.IdempotencyService;

@RestController
@RequestMapping("/api/v1/webhooks/stripe")
@RequiredArgsConstructor
@Slf4j
public class StripeWebhookController {

    @Value("${stripe.webhook-secret}")
    private String endpointSecret;

    @Value("${internal.api.key}")
    private String internalApiKey;

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final LicenseGeneratorService licenseGeneratorService;
    private final RevenueDistributionService revenueDistributionService;
    private final SellerStatsUpdateService sellerStatsUpdateService;
    private final IdempotencyService idempotencyService;
    private final CartServiceClient cartServiceClient;

    @PostMapping
    @Transactional
    public ResponseEntity<String> handleStripeEvent(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {

        Event event = null;

        try {
            event = Webhook.constructEvent(payload, sigHeader, endpointSecret);
        } catch (SignatureVerificationException e) {
            log.error("Webhook signature verification failed.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid signature");
        }

        log.info("Received Stripe event: {} with ID: {}", event.getType(), event.getId());

        // Deduplication check
        if (idempotencyService.getRecord(event.getId()).isPresent()) {
            log.info("Event already processed: {}", event.getId());
            return ResponseEntity.ok("Success (Duplicate)");
        }

        switch (event.getType()) {

            case "payment_intent.succeeded":
                try {
                    PaymentIntent paymentIntent =
                            (PaymentIntent) event.getDataObjectDeserializer()
                                    .deserializeUnsafe();

                    handlePaymentIntentSucceeded(paymentIntent);

                } catch (Exception e) {
                    log.error("Failed to deserialize payment_intent.succeeded", e);
                }
                break;

            case "payment_intent.payment_failed":
                try {
                    PaymentIntent failedIntent =
                            (PaymentIntent) event.getDataObjectDeserializer()
                                    .deserializeUnsafe();

                    handlePaymentIntentFailed(failedIntent);

                } catch (Exception e) {
                    log.error("Failed to deserialize payment_intent.payment_failed", e);
                }
                break;

            default:
                log.info("Unhandled event type: {}", event.getType());
        }

        idempotencyService.saveRecord(event.getId(), "STRIPE_WEBHOOK", "PROCESSED", 200);

        return ResponseEntity.ok("Success");
    }

    private void handlePaymentIntentSucceeded(PaymentIntent paymentIntent) {
        String paymentIntentId = paymentIntent.getId();
        
        Payment payment = paymentRepository.findByProviderTransactionId(paymentIntentId)
                .orElse(null);
                
        if (payment == null) {
            log.error("Payment not found for Intent ID: {}", paymentIntentId);
            return;
        }

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            log.info("Payment already processed: {}", paymentIntentId);
            return;
        }

        payment.setStatus(PaymentStatus.SUCCESS);
        paymentRepository.save(payment);

        Order order = payment.getOrder();
        order.setStatus(OrderStatus.PAID);
        orderRepository.save(order);

        // 1. Generate Licenses
        licenseGeneratorService.generateLicensesForOrder(order.getItems(), order.getUserId());
        
        // 2. Distribute Revenue
        revenueDistributionService.distributeRevenue(order.getItems());

        // 3. Cập nhật seller stats
        sellerStatsUpdateService.updateSellerStatsForOrder(order);

        for (OrderItem item : order.getItems()) {
            try {
                cartServiceClient.internalRemoveItem(order.getUserId(), internalApiKey, item.getProductId());
                log.info("Removed product {} from cart of user {}", item.getProductId(), order.getUserId());
            } catch (Exception e) {
                log.error("Failed to remove product {} from cart: {}", item.getProductId(), e.getMessage());
            }
        }

        log.info("Successfully processed payment and generated assets for Order: {}", order.getId());
    }

    private void handlePaymentIntentFailed(PaymentIntent paymentIntent) {
        String paymentIntentId = paymentIntent.getId();
        
        Payment payment = paymentRepository.findByProviderTransactionId(paymentIntentId)
                .orElse(null);
                
        if (payment != null) {
            payment.setStatus(PaymentStatus.FAILED);
            paymentRepository.save(payment);

            Order order = payment.getOrder();
            order.setStatus(OrderStatus.FAILED);
            orderRepository.save(order);
            
            log.info("Marked payment and order as FAILED for intent: {}", paymentIntentId);
        }
    }
}

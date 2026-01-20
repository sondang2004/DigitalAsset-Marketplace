package com.digitalasset.api_gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@RestController
public class FallbackController {

    @GetMapping("/fallback/auth")
    public Mono<ResponseEntity<Map<String, Object>>> authFallback() {
        return createFallbackResponse(
                "Auth Service is temporarily unavailable. Please try again later.",
                "auth-service",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @GetMapping("/fallback/product")
    public Mono<ResponseEntity<Map<String, Object>>> productFallback() {
        return createFallbackResponse(
                "Product Service is temporarily unavailable. Please try again later.",
                "product-service",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @GetMapping("/fallback/cart")
    public Mono<ResponseEntity<Map<String, Object>>> cartFallback() {
        return createFallbackResponse(
                "Cart Service is temporarily unavailable. Please try again later.",
                "cart-service",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @GetMapping("/fallback/payment")
    public Mono<ResponseEntity<Map<String, Object>>> paymentFallback() {
        return createFallbackResponse(
                "Payment Service is temporarily unavailable. Please try again later.",
                "payment-service",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @GetMapping("/fallback/download")
    public Mono<ResponseEntity<Map<String, Object>>> downloadFallback() {
        return createFallbackResponse(
                "Download Service is temporarily unavailable. Please try again later.",
                "download-service",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    @GetMapping("/fallback/gateway")
    public Mono<ResponseEntity<Map<String, Object>>> gatewayFallback() {
        return createFallbackResponse(
                "API Gateway is experiencing issues. Please try again later.",
                "api-gateway",
                HttpStatus.SERVICE_UNAVAILABLE
        );
    }

    private Mono<ResponseEntity<Map<String, Object>>> createFallbackResponse(String message, String service, HttpStatus status) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "SERVICE_UNAVAILABLE");
        response.put("service", service);
        response.put("message", message);
        response.put("timestamp", System.currentTimeMillis());
        response.put("suggested_action", "Retry after 30 seconds");

        return Mono.just(ResponseEntity.status(status).body(response));
    }

    @GetMapping("/health")
    public Mono<ResponseEntity<Map<String, Object>>> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("service", "api-gateway");
        health.put("timestamp", System.currentTimeMillis());
        health.put("version", "1.0.0");

        return Mono.just(ResponseEntity.ok(health));
    }
}

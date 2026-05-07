package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.RefundRequest;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.domain.enums.RefundStatus;
import com.digitalasset.payment_service.dto.request.RefundRequestDto;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.RefundRequestRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@RestController
@RequestMapping("/api/v1/refunds")
@RequiredArgsConstructor
public class RefundController {

    private final RefundRequestRepository refundRequestRepository;
    private final OrderRepository orderRepository;

    @PostMapping("/request")
    public ApiResponse<String> requestRefund(@Valid @RequestBody RefundRequestDto request,
            @AuthenticationPrincipal Jwt jwt) {
        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        if (!order.getUserId().equals(jwt.getSubject())) {
            throw new IllegalArgumentException("Unauthorized to request refund for this order");
        }

        if (order.getStatus() != OrderStatus.PAID) {
            throw new IllegalStateException("Order is not eligible for refund");
        }

        long daysBetween = ChronoUnit.DAYS.between(order.getCreatedAt(), LocalDateTime.now());
        if (daysBetween > 30) {
            throw new IllegalStateException("Refund window has expired (30 days limit)");
        }

        boolean alreadyRequested = refundRequestRepository.existsByOrderIdAndStatusNot(
                request.getOrderId(), RefundStatus.REJECTED);
        if (alreadyRequested) {
            throw new IllegalStateException("A refund request has already been submitted for this order");
        }

        RefundRequest refundRequest = RefundRequest.builder()
                .order(order)
                .userId(order.getUserId())
                .reason(request.getReason())
                .status(RefundStatus.PENDING)
                .build();

        refundRequestRepository.save(refundRequest);

        return ApiResponse.<String>builder()
                .code(200)
                .message("Refund requested successfully")
                .result("Refund requested")
                .build();
    }
}

package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.LicenseKeyDto;
import com.digitalasset.payment_service.dto.response.OrderResponse;
import com.digitalasset.payment_service.repository.LicenseKeyRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

        private final OrderRepository orderRepository;
        private final LicenseKeyRepository licenseKeyRepository;

        @GetMapping("/{id}")
        public ApiResponse<OrderResponse> getOrder(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
                Order order = orderRepository.findById(id)
                                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

                if (!order.getUserId().equals(jwt.getSubject())) {
                        throw new IllegalArgumentException("Unauthorized to access this order");
                }

                List<LicenseKey> licenses = licenseKeyRepository.findByOrderItemOrderId(order.getId());
                List<LicenseKeyDto> licenseDtos = licenses.stream()
                                .map(l -> LicenseKeyDto.builder()
                                                .productId(l.getProductId())
                                                .keyString(l.getKeyString())
                                                .build())
                                .collect(Collectors.toList());

                OrderResponse response = OrderResponse.builder()
                                .id(order.getId())
                                .status(order.getStatus())
                                .totalAmount(order.getTotalAmount())
                                .createdAt(order.getCreatedAt())
                                .licenses(licenseDtos)
                                .build();

                return ApiResponse.<OrderResponse>builder()
                    .code(200)
                .message("Order fetched successfully")
                .result(response)
                .build();
    }
}

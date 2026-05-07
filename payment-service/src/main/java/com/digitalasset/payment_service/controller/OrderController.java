package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.*;
import com.digitalasset.payment_service.repository.LicenseKeyRepository;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.service.CheckoutService;
import com.digitalasset.payment_service.service.OrderStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderRepository orderRepository;
    private final LicenseKeyRepository licenseKeyRepository;
    private final CheckoutService checkoutService;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatsService orderStatsService;

    @GetMapping("/{id}")
    public ApiResponse<OrderResponse> getOrder(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        Order order = orderRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        if (!order.getUserId().equals(jwt.getSubject())) {
                throw new IllegalArgumentException("Unauthorized to access this order");
        }

        List<LicenseKey> licenses = licenseKeyRepository.findByOrderItemOrderId(order.getId());
        List<LicenseKeyDto> licenseDtos = licenses.stream()
                .map(license -> {
                    OrderItem orderItem = license.getOrderItem(); // Lấy orderItem từ license
                    return LicenseKeyDto.builder()
                            .productId(license.getProductId())
                            .keyString(license.getKeyString())
                            .productName(orderItem != null ? orderItem.getProductName() : null)
                            .priceAtPurchase(orderItem != null ? orderItem.getPriceAtPurchase() : null)
                            .build();
                })
                .collect(Collectors.toList());

        List<OrderItemResponse> orderItemResponses = order.getItems().stream()
                .map(item -> OrderItemResponse.builder()
                        .productId(item.getProductId())
                        .sellerId(item.getSellerId())
                        .priceAtPurchase(item.getPriceAtPurchase())
                        .build())
                .collect(Collectors.toList());

        OrderResponse response = OrderResponse.builder()
                .id(order.getId())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .subtotal(order.getSubtotal())
                .platformFee(order.getPlatformFee())
                .discount(order.getDiscount())
                .createdAt(order.getCreatedAt())
                .licenses(licenseDtos)
                .orderItems(orderItemResponses)
                .build();

        return ApiResponse.<OrderResponse>builder()
            .code(200)
            .message("Order fetched successfully")
            .result(response)
            .build();
    }

    @GetMapping("/my-orders")
    public ApiResponse<Page<OrderResponse>> getMyOrders(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) OrderStatus status
    ){
        String userId = jwt.getSubject();
        Page<OrderResponse> orders = checkoutService.getOrdersByUser(userId, page, size, status);

        return ApiResponse.<Page<OrderResponse>>builder()
                .code(200)
                .message("Orders retrieved successfully")
                .result(orders)
                .build();
    }

    @GetMapping("/my-orders/stats")
    public ApiResponse<OrderStatsResponse> getMyOrdersStats(@AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getSubject();
        OrderStatsResponse stats = orderStatsService.getUserOrderStats(userId);
        return ApiResponse.<OrderStatsResponse>builder()
                .code(HttpStatus.OK.value())
                .message("Success")
                .result(stats)
                .build();
    }

    @GetMapping("/{id}/items")
    public ApiResponse<List<OrderItemResponse>> getOrderItems(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        // check quyền user
        if (!order.getUserId().equals(jwt.getSubject())) {
            throw new IllegalArgumentException("Unauthorized to access this order");
        }

        List<OrderItemResponse> items = orderItemRepository.findByOrderId(id)
                .stream()
                .map(item -> OrderItemResponse.builder()
                        .productId(item.getProductId())
                        .sellerId(item.getSellerId())
                        .priceAtPurchase(item.getPriceAtPurchase())
                        .build())
                .toList();

        return ApiResponse.<List<OrderItemResponse>>builder()
                .code(200)
                .message("Order items retrieved successfully")
                .result(items)
                .build();
    }
}

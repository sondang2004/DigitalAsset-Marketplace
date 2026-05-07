package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.CartServiceClient;
import com.digitalasset.payment_service.client.ProductServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.external.CartItemDto;
import com.digitalasset.payment_service.dto.external.CheckoutPayload;
import com.digitalasset.payment_service.dto.external.ProductResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.LicenseKeyDto;
import com.digitalasset.payment_service.dto.response.OrderItemResponse;
import com.digitalasset.payment_service.dto.response.OrderResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CheckoutService {

    private final CartServiceClient cartServiceClient;
    private final ProductServiceClient productServiceClient;
    private final OrderRepository orderRepository;

    @Transactional
    public OrderResponse processCheckout(String userId) {
        // 1. Get cart items
        ApiResponse<CheckoutPayload> cartResponse = cartServiceClient.proceedToCheckout();
        if (cartResponse.getCode() != 200 || cartResponse.getResult() == null) {
            throw new IllegalStateException("Failed to process cart for checkout: " + cartResponse.getMessage());
        }

        CheckoutPayload cartPayload = cartResponse.getResult();

        if (cartPayload.getItems() == null || cartPayload.getItems().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }
        if (cartPayload.getTotalAmount() == null || cartPayload.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Invalid total amount from cart");
        }

        // 2. Validate products và tạo orderItems
        List<OrderItem> orderItems = new ArrayList<>();
        for (CartItemDto cartItem : cartPayload.getItems()) {
            if (Boolean.FALSE.equals(cartItem.getIsSelected())) {
                continue;
            }

            ApiResponse<ProductResponse> productRes = productServiceClient.getProduct(cartItem.getProductId());
            if (productRes.getCode() != 200 || productRes.getResult() == null) {
                throw new IllegalStateException("Product not found: " + cartItem.getProductId());
            }

            ProductResponse product = productRes.getResult();
            if (!"APPROVED".equals(product.getStatus())) {
                throw new IllegalStateException("Product is not approved for sale: " + cartItem.getProductId());
            }

            if (product.getPrice().compareTo(cartItem.getAddedPrice()) != 0) {
                throw new IllegalStateException("Price mismatch for product: " + cartItem.getProductId());
            }

            OrderItem orderItem = OrderItem.builder()
                    .productId(cartItem.getProductId())
                    .sellerId(product.getSellerId())
                    .priceAtPurchase(product.getPrice())
                    .quantity(1)
                    .productName(product.getTitle())
                    .build();
            orderItems.add(orderItem);
        }

        if (orderItems.isEmpty()) {
            throw new IllegalStateException("No selected items in cart");
        }

        // 3. Tính toán subtotal, platformFee, discount dựa trên orderItems (chính xác)
        BigDecimal subtotal = orderItems.stream()
                .map(OrderItem::getPriceAtPurchase)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal platformFee = cartPayload.getPlatformFee() != null ?
                cartPayload.getPlatformFee() : subtotal.multiply(new BigDecimal("0.10"));

        BigDecimal discount = subtotal.add(platformFee).subtract(cartPayload.getTotalAmount());
        if (discount.compareTo(BigDecimal.ZERO) < 0) discount = BigDecimal.ZERO;

        // 4. Tạo Order
        Order order = Order.builder()
                .userId(userId)
                .status(OrderStatus.PENDING)
                .totalAmount(cartPayload.getTotalAmount())
                .subtotal(subtotal)
                .platformFee(platformFee)
                .discount(discount)
                .build();

        for (OrderItem item : orderItems) {
            item.setOrder(order);
        }
        order.setItems(orderItems);

        order = orderRepository.save(order);

        return OrderResponse.builder()
                .id(order.getId())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .subtotal(order.getSubtotal())
                .platformFee(order.getPlatformFee())
                .discount(order.getDiscount())
                .createdAt(order.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrdersByUser(String userId, int page, int size, OrderStatus status) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Order> orders;

        if(status != null) {
            orders = orderRepository.findByUserIdAndStatusWithItems(userId, status, pageable);
        } else {
            orders = orderRepository.findByUserIdWithItems(userId, pageable);
        }

        return orders.map(order -> {
            List<LicenseKeyDto> licenseDtos = order.getItems().stream()
                    .filter(item -> item.getLicenseKey() != null)
                    .map(item -> LicenseKeyDto.builder()
                            .productId(item.getProductId())
                            .keyString(item.getLicenseKey().getKeyString())
                            .productName(item.getProductName())
                            .priceAtPurchase(item.getPriceAtPurchase())
                            .build())
                    .collect(Collectors.toList());

            List<OrderItemResponse> orderItemResponses = order.getItems().stream()
                    .map(item -> OrderItemResponse.builder()
                            .productId(item.getProductId())
                            .sellerId(item.getSellerId())
                            .priceAtPurchase(item.getPriceAtPurchase())
                            .build())
                    .collect(Collectors.toList());

            return OrderResponse.builder()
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
        });
    }
}

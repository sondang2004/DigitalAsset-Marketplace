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
import com.digitalasset.payment_service.dto.response.OrderResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CheckoutService {

    private final CartServiceClient cartServiceClient;
    private final ProductServiceClient productServiceClient;
    private final OrderRepository orderRepository;

    @Transactional
    public OrderResponse processCheckout(String userId) {
        // 1. Get cart items
        ApiResponse<CheckoutPayload> cartResponse = cartServiceClient.proceedToCheckout(userId);
        if (cartResponse.getCode() != 200 || cartResponse.getResult() == null) {
            throw new IllegalStateException("Failed to process cart for checkout: " + cartResponse.getMessage());
        }

        CheckoutPayload cartPayload = cartResponse.getResult();
        if (cartPayload.getItems() == null || cartPayload.getItems().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }

        // 2. Validate products and calculate total
        BigDecimal calculatedTotal = BigDecimal.ZERO;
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

            BigDecimal lineTotal = product.getPrice().multiply(new BigDecimal(cartItem.getQuantity().toString()));
            calculatedTotal = calculatedTotal.add(lineTotal);

            OrderItem orderItem = OrderItem.builder()
                    .productId(cartItem.getProductId())
                    .sellerId(product.getSellerId())
                    .priceAtPurchase(product.getPrice())
                    .quantity(cartItem.getQuantity())
                    .build();

            orderItems.add(orderItem);
        }

        // 3. Create PENDING Order
        Order order = Order.builder()
                .userId(userId)
                .status(OrderStatus.PENDING)
                .totalAmount(calculatedTotal)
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
                .createdAt(order.getCreatedAt())
                .build();
    }
}

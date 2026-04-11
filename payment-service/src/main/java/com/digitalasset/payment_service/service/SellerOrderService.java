package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.dto.response.SellerOrderResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerOrderService {
    private final OrderItemRepository orderItemRepository;
    private final OrderRepository orderRepository;
    private static final BigDecimal PLATFORM_FEE_RATE = new BigDecimal("0.10"); // 10% phí nền tảng

    @Transactional(readOnly = true)
    public Page<SellerOrderResponse> getSellerOrders(UUID sellerId, String status, Pageable pageable) {
        log.info("Getting orders for seller: {}, status: {}", sellerId, status);

        // Lấy tất cả order items của seller
        Page<OrderItem> orderItems;
        if (status != null && !status.isEmpty()) {
            // Có filter theo status
            orderItems = orderItemRepository.findBySellerIdAndOrderStatus(sellerId, status, pageable);
        } else {
            orderItems = orderItemRepository.findBySellerId(sellerId, pageable);
        }

        List<SellerOrderResponse> responses = orderItems.getContent().stream()
                .map(this::toSellerOrderResponse)
                .collect(Collectors.toList());

        return new PageImpl<>(responses, pageable, orderItems.getTotalElements());
    }

    private SellerOrderResponse toSellerOrderResponse(OrderItem orderItem) {
        Order order = orderItem.getOrder();
        BigDecimal platformFee = orderItem.getPriceAtPurchase().multiply(PLATFORM_FEE_RATE);
        BigDecimal netAmount = orderItem.getPriceAtPurchase().subtract(platformFee);

        return SellerOrderResponse.builder()
                .orderId(order.getId())
                .productId(orderItem.getProductId())
                .productTitle("Sản phẩm " + orderItem.getProductId().toString().substring(0, 8)) // Tạm thời
                .buyerName("Khách hàng") // Cần lấy từ user service
                .buyerEmail("") // Cần lấy từ user service
                .priceAtPurchase(orderItem.getPriceAtPurchase())
                .platformFee(platformFee)
                .netAmount(netAmount)
                .status(order.getStatus().name())
                .createdAt(order.getCreatedAt())
                .paymentMethod("STRIPE")
                .build();
    }
}

package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.dto.Projection.OrderStatsProjection;
import com.digitalasset.payment_service.dto.response.OrderStatsResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderStatsService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public OrderStatsResponse getUserOrderStats(String userId) {
        // Lấy tổng số orders và tổng tiền
        OrderStatsProjection stats = orderRepository.getOrderStatsByUserId(userId);

        Long totalOrders = stats.getTotalOrders();
        BigDecimal totalSpent = stats.getTotalSpent();
        // Lấy order gần nhất
        LocalDateTime lastOrderDate = orderRepository.findFirstByUserIdOrderByCreatedAtDesc(userId)
                .map(Order::getCreatedAt)
                .orElse(null);

        // Đếm sản phẩm riêng biệt đã mua
        long distinctProducts = orderItemRepository.countDistinctProductsByUserId(userId);

        return new OrderStatsResponse(
                totalOrders != null ? totalOrders : 0L,
                totalSpent != null ? totalSpent : BigDecimal.ZERO,
                lastOrderDate,
                distinctProducts
        );
    }
}

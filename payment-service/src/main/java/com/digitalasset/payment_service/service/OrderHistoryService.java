package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.dto.response.OrderHistory;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderHistoryService {

    private final OrderRepository orderRepository;

    @Transactional(readOnly = true)
    public Page<OrderHistory> getOrderHistory(String userId, int page, int limit) {
        log.info("Getting order history for user: {}, page: {}, limit: {}", userId, page, limit);

        Pageable pageable = PageRequest.of(page, limit, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Order> orderPage = orderRepository.findByUserId(userId, pageable);

        if (orderPage.isEmpty()) {
            return Page.empty(pageable);
        }

        List<OrderHistory> content = orderPage.getContent().stream()
                .map(this::toOrderHistoryDto)
                .collect(Collectors.toList());

        return new PageImpl<>(content, pageable, orderPage.getTotalElements());
    }

    private OrderHistory toOrderHistoryDto(Order order) {
        List<OrderHistory.OrderItem> items = order.getItems().stream()
                .map(this::toOrderHistoryItem)
                .collect(Collectors.toList());

        List<OrderHistory.LicenseKey> licenses = order.getItems().stream()
                .filter(item -> item.getLicenseKey() != null)
                .map(item -> OrderHistory.LicenseKey.builder()
                        .productId(item.getProductId())
                        .keyString(item.getLicenseKey().getKeyString())
                        .productName(item.getProductName())
                        .priceAtPurchase(item.getPriceAtPurchase())
                        .build())
                .collect(Collectors.toList());

        return OrderHistory.builder()
                .id(order.getId())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .createdAt(order.getCreatedAt())
                .items(items)
                .licenses(licenses)
                .totalItems(items.size())
                .build();
    }

    private OrderHistory.OrderItem toOrderHistoryItem(OrderItem item) {
        return OrderHistory.OrderItem.builder()
                .productId(item.getProductId())
                .sellerId(item.getSellerId())
                .priceAtPurchase(item.getPriceAtPurchase())
                .productName(item.getProductName())
                .build();
    }
}
package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.AdminOrderListResponse;
import com.digitalasset.payment_service.dto.response.AdminOrderResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminOrderService {
    private final OrderRepository orderRepository;
    private final UserServiceClient userServiceClient;

    // Danh sách orders (có phân trang, lọc theo status)
    public Page<AdminOrderListResponse> getAllOrders(OrderStatus status, Pageable pageable) {
        Page<Order> orders = (status != null)
                ? orderRepository.findByStatus(status, pageable)
                : orderRepository.findAll(pageable);

        return orders.map(order -> {
            // Lấy tên sản phẩm đầu tiên
            String productName = order.getItems() != null && !order.getItems().isEmpty()
                    ? order.getItems().get(0).getProductName()
                    : "N/A";

            String userEmail = null;
            String userName = null;
            try {
                ApiResponse<UserInfoResponse> userResp = userServiceClient.getUserInfo(UUID.fromString(order.getUserId()));
                if (userResp != null && userResp.getCode() == 200 && userResp.getResult() != null) {
                    userEmail = userResp.getResult().getEmail();
                    userName = userResp.getResult().getFirstName() + " " + userResp.getResult().getLastName();
                }
            } catch (Exception e) {
                log.warn("Cannot fetch user info for {}", order.getUserId());
            }

            return AdminOrderListResponse.builder()
                    .id(order.getId())
                    .userId(order.getUserId())
                    .userEmail(userEmail)
                    .userName(userName)
                    .productName(productName)
                    .totalAmount(order.getTotalAmount())
                    .status(order.getStatus().name())
                    .createdAt(order.getCreatedAt())
                    .build();
        });
    }

    // Chi tiết order (kèm danh sách sản phẩm)
    public AdminOrderResponse getOrderById(UUID id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        String userEmail = null;
        String userName = null;
        try {
            ApiResponse<UserInfoResponse> userResp = userServiceClient.getUserInfo(UUID.fromString(order.getUserId()));
            if (userResp != null && userResp.getCode() == 200 && userResp.getResult() != null) {
                userEmail = userResp.getResult().getEmail();
                userName = userResp.getResult().getFirstName() + " " + userResp.getResult().getLastName();
            }
        } catch (Exception e) {
            log.warn("Cannot fetch user info for {}", order.getUserId());
        }

        var items = order.getItems().stream()
                .map(item -> AdminOrderResponse.OrderItemDetail.builder()
                        .productId(item.getProductId())
                        .productName(item.getProductName())
                        .sellerId(item.getSellerId())
                        .priceAtPurchase(item.getPriceAtPurchase())
                        .quantity(item.getQuantity())
                        .build())
                .collect(Collectors.toList());

        return AdminOrderResponse.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .userEmail(userEmail)
                .userName(userName)
                .totalAmount(order.getTotalAmount())
                .status(order.getStatus().name())
                .createdAt(order.getCreatedAt())
                .items(items)
                .build();
    }
}
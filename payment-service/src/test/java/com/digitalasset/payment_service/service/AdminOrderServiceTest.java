package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.AdminOrderListResponse;
import com.digitalasset.payment_service.dto.response.AdminOrderResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserServiceClient userServiceClient;

    @InjectMocks
    private AdminOrderService adminOrderService;

    private final UUID userUuid = UUID.randomUUID();

    @Test
    void getAllOrders_WithStatus_ShouldMapOrderAndUserInfo() {
        Order order = buildOrder();
        PageRequest pageable = PageRequest.of(0, 10);
        when(orderRepository.findByStatus(OrderStatus.PAID, pageable)).thenReturn(new PageImpl<>(List.of(order)));
        when(userServiceClient.getUserInfo(userUuid)).thenReturn(ApiResponse.success(userInfo()));

        Page<AdminOrderListResponse> result = adminOrderService.getAllOrders(OrderStatus.PAID, pageable);

        assertThat(result.getContent()).hasSize(1);
        AdminOrderListResponse response = result.getContent().get(0);
        assertThat(response.getUserEmail()).isEqualTo("buyer@example.com");
        assertThat(response.getUserName()).isEqualTo("Buyer One");
        assertThat(response.getProductName()).isEqualTo("Asset Pack");
        verify(orderRepository).findByStatus(OrderStatus.PAID, pageable);
        verify(orderRepository, never()).findAll(pageable);
    }

    @Test
    void getAllOrders_WhenUserLookupFailsAndNoItems_ShouldReturnFallbackFields() {
        Order order = buildOrder();
        order.setItems(List.of());
        PageRequest pageable = PageRequest.of(0, 10);
        when(orderRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(order)));
        when(userServiceClient.getUserInfo(userUuid)).thenThrow(new RuntimeException("down"));

        Page<AdminOrderListResponse> result = adminOrderService.getAllOrders(null, pageable);

        assertThat(result.getContent().get(0).getUserEmail()).isNull();
        assertThat(result.getContent().get(0).getProductName()).isEqualTo("N/A");
        verify(orderRepository).findAll(pageable);
    }

    @Test
    void getOrderById_WhenExists_ShouldReturnDetails() {
        Order order = buildOrder();
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        when(userServiceClient.getUserInfo(userUuid)).thenReturn(ApiResponse.success(userInfo()));

        AdminOrderResponse response = adminOrderService.getOrderById(order.getId());

        assertThat(response.getId()).isEqualTo(order.getId());
        assertThat(response.getUserEmail()).isEqualTo("buyer@example.com");
        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().get(0).getProductName()).isEqualTo("Asset Pack");
    }

    @Test
    void getOrderById_WhenNotFound_ShouldThrow() {
        UUID orderId = UUID.randomUUID();
        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminOrderService.getOrderById(orderId))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Order not found");
    }

    private Order buildOrder() {
        UUID orderId = UUID.randomUUID();
        Order order = Order.builder()
                .id(orderId)
                .userId(userUuid.toString())
                .status(OrderStatus.PAID)
                .subtotal(new BigDecimal("100000"))
                .platformFee(new BigDecimal("10000"))
                .discount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("110000"))
                .createdAt(LocalDateTime.now())
                .build();
        OrderItem item = OrderItem.builder()
                .order(order)
                .productId(UUID.randomUUID())
                .sellerId(UUID.randomUUID())
                .productName("Asset Pack")
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(1)
                .build();
        order.setItems(List.of(item));
        return order;
    }

    private UserInfoResponse userInfo() {
        return UserInfoResponse.builder()
                .id(userUuid)
                .email("buyer@example.com")
                .firstName("Buyer")
                .lastName("One")
                .build();
    }
}

package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.LicenseStatus;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.OrderResponse;
import com.digitalasset.payment_service.dto.response.OrderStatsResponse;
import com.digitalasset.payment_service.repository.LicenseKeyRepository;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.service.CheckoutService;
import com.digitalasset.payment_service.service.OrderStatsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_order_controller_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "stripe.secret-key=sk_test",
        "stripe.publishable-key=pk_test",
        "stripe.webhook-secret=whsec_test",
        "keycloak.server-url=http://localhost:8080",
        "keycloak.realm=digital-asset"
})
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderRepository orderRepository;

    @MockitoBean
    private LicenseKeyRepository licenseKeyRepository;

    @MockitoBean
    private CheckoutService checkoutService;

    @MockitoBean
    private OrderItemRepository orderItemRepository;

    @MockitoBean
    private OrderStatsService orderStatsService;

    private final String userId = "user-123";

    @Test
    @WithMockUser
    void getOrder_WhenOrderBelongsToUser_ShouldReturnOrder() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID sellerId = UUID.randomUUID();
        OrderItem item = OrderItem.builder()
                .productId(productId)
                .sellerId(sellerId)
                .productName("Asset Pack")
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(1)
                .build();
        Order order = Order.builder()
                .id(orderId)
                .userId(userId)
                .status(OrderStatus.PAID)
                .subtotal(new BigDecimal("100000"))
                .platformFee(new BigDecimal("10000"))
                .discount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("110000"))
                .items(List.of(item))
                .build();
        LicenseKey license = LicenseKey.builder()
                .orderItem(item)
                .productId(productId)
                .userId(userId)
                .keyString("AAAAA-BBBBB-CCCCC-DDDDD-EEEEE")
                .status(LicenseStatus.ACTIVE)
                .build();

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(licenseKeyRepository.findByOrderItemOrderId(orderId)).thenReturn(List.of(license));

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .with(jwt().jwt(jwt -> jwt.subject(userId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Order fetched successfully"))
                .andExpect(jsonPath("$.result.id").value(orderId.toString()))
                .andExpect(jsonPath("$.result.licenses[0].keyString").value("AAAAA-BBBBB-CCCCC-DDDDD-EEEEE"))
                .andExpect(jsonPath("$.result.orderItems[0].productId").value(productId.toString()));
    }

    @Test
    @WithMockUser
    void getMyOrders_ShouldDelegateToCheckoutService() throws Exception {
        OrderResponse orderResponse = OrderResponse.builder()
                .id(UUID.randomUUID())
                .status(OrderStatus.PAID)
                .totalAmount(new BigDecimal("110000"))
                .build();
        when(checkoutService.getOrdersByUser(eq(userId), eq(0), eq(10), eq(OrderStatus.PAID)))
                .thenReturn(new PageImpl<>(List.of(orderResponse)));

        mockMvc.perform(get("/api/v1/orders/my-orders")
                        .param("status", "PAID")
                        .with(jwt().jwt(jwt -> jwt.subject(userId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Orders retrieved successfully"))
                .andExpect(jsonPath("$.result.content[0].status").value("PAID"));
    }

    @Test
    @WithMockUser
    void getMyOrdersStats_ShouldReturnStats() throws Exception {
        OrderStatsResponse response = new OrderStatsResponse(3L, new BigDecimal("330000"), null, 2L);
        when(orderStatsService.getUserOrderStats(userId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/orders/my-orders/stats")
                        .with(jwt().jwt(jwt -> jwt.subject(userId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result.totalOrders").value(3))
                .andExpect(jsonPath("$.result.totalSpent").value(330000));
    }

    @Test
    @WithMockUser
    void getOrderItems_WhenOrderBelongsToUser_ShouldReturnItems() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID sellerId = UUID.randomUUID();
        Order order = Order.builder()
                .id(orderId)
                .userId(userId)
                .status(OrderStatus.PAID)
                .items(List.of())
                .build();
        OrderItem item = OrderItem.builder()
                .productId(productId)
                .sellerId(sellerId)
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(1)
                .productName("Asset Pack")
                .build();

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrderId(orderId)).thenReturn(List.of(item));

        mockMvc.perform(get("/api/v1/orders/{id}/items", orderId)
                        .with(jwt().jwt(jwt -> jwt.subject(userId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Order items retrieved successfully"))
                .andExpect(jsonPath("$.result[0].productId").value(productId.toString()))
                .andExpect(jsonPath("$.result[0].sellerId").value(sellerId.toString()));
    }
}

package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.CartServiceClient;
import com.digitalasset.payment_service.client.ProductServiceClient;
import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.LicenseStatus;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.external.CartItemDto;
import com.digitalasset.payment_service.dto.external.CheckoutPayload;
import com.digitalasset.payment_service.dto.external.ProductResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.OrderResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock
    private CartServiceClient cartServiceClient;

    @Mock
    private ProductServiceClient productServiceClient;

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private CheckoutService checkoutService;

    private final String userId = "user-123";
    private final UUID productId = UUID.randomUUID();
    private final UUID sellerId = UUID.randomUUID();

    @Test
    void processCheckout_WhenValidCart_ShouldCreatePendingOrder() {
        CartItemDto cartItem = new CartItemDto(productId, sellerId, new BigDecimal("100000"), 1, true);
        CheckoutPayload payload = new CheckoutPayload(List.of(cartItem), new BigDecimal("110000"), new BigDecimal("10000"), BigDecimal.ZERO);
        ProductResponse product = new ProductResponse(productId, sellerId, new BigDecimal("100000"), "APPROVED",
                "Asset Pack", null, null, null, null, null, null, null);

        when(cartServiceClient.proceedToCheckout()).thenReturn(ApiResponse.success(payload));
        when(productServiceClient.getProduct(productId)).thenReturn(ApiResponse.success(product));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(UUID.randomUUID());
            return order;
        });

        OrderResponse response = checkoutService.processCheckout(userId);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.getSubtotal()).isEqualByComparingTo("100000");
        assertThat(response.getPlatformFee()).isEqualByComparingTo("10000");
        assertThat(response.getDiscount()).isEqualByComparingTo("0");

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(orderCaptor.capture());
        Order savedOrder = orderCaptor.getValue();
        assertThat(savedOrder.getUserId()).isEqualTo(userId);
        assertThat(savedOrder.getItems()).hasSize(1);
        assertThat(savedOrder.getItems().get(0).getOrder()).isSameAs(savedOrder);
        assertThat(savedOrder.getItems().get(0).getProductName()).isEqualTo("Asset Pack");
    }

    @Test
    void processCheckout_WhenCartServiceFails_ShouldThrow() {
        when(cartServiceClient.proceedToCheckout()).thenReturn(ApiResponse.error("Cart unavailable"));

        assertThatThrownBy(() -> checkoutService.processCheckout(userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to process cart");

        verify(orderRepository, never()).save(any());
    }

    @Test
    void processCheckout_WhenCartIsEmpty_ShouldThrow() {
        CheckoutPayload payload = new CheckoutPayload(List.of(), new BigDecimal("1000"), null, null);
        when(cartServiceClient.proceedToCheckout()).thenReturn(ApiResponse.success(payload));

        assertThatThrownBy(() -> checkoutService.processCheckout(userId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cart is empty");
    }

    @Test
    void processCheckout_WhenProductNotApproved_ShouldThrow() {
        CartItemDto cartItem = new CartItemDto(productId, sellerId, new BigDecimal("100000"), 1, true);
        CheckoutPayload payload = new CheckoutPayload(List.of(cartItem), new BigDecimal("110000"), new BigDecimal("10000"), BigDecimal.ZERO);
        ProductResponse product = new ProductResponse(productId, sellerId, new BigDecimal("100000"), "PENDING",
                "Asset Pack", null, null, null, null, null, null, null);

        when(cartServiceClient.proceedToCheckout()).thenReturn(ApiResponse.success(payload));
        when(productServiceClient.getProduct(productId)).thenReturn(ApiResponse.success(product));

        assertThatThrownBy(() -> checkoutService.processCheckout(userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not approved");
    }

    @Test
    void processCheckout_WhenPriceMismatch_ShouldThrow() {
        CartItemDto cartItem = new CartItemDto(productId, sellerId, new BigDecimal("90000"), 1, true);
        CheckoutPayload payload = new CheckoutPayload(List.of(cartItem), new BigDecimal("99000"), new BigDecimal("9000"), BigDecimal.ZERO);
        ProductResponse product = new ProductResponse(productId, sellerId, new BigDecimal("100000"), "APPROVED",
                "Asset Pack", null, null, null, null, null, null, null);

        when(cartServiceClient.proceedToCheckout()).thenReturn(ApiResponse.success(payload));
        when(productServiceClient.getProduct(productId)).thenReturn(ApiResponse.success(product));

        assertThatThrownBy(() -> checkoutService.processCheckout(userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Price mismatch");
    }

    @Test
    void processCheckout_WhenNoSelectedItems_ShouldThrow() {
        CartItemDto cartItem = new CartItemDto(productId, sellerId, new BigDecimal("100000"), 1, false);
        CheckoutPayload payload = new CheckoutPayload(List.of(cartItem), new BigDecimal("110000"), new BigDecimal("10000"), BigDecimal.ZERO);

        when(cartServiceClient.proceedToCheckout()).thenReturn(ApiResponse.success(payload));

        assertThatThrownBy(() -> checkoutService.processCheckout(userId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No selected items");
        verify(productServiceClient, never()).getProduct(any());
    }

    @Test
    void getOrdersByUser_WithStatus_ShouldMapOrderItemsAndLicenses() {
        LicenseKey license = LicenseKey.builder()
                .productId(productId)
                .userId(userId)
                .keyString("AAAAA-BBBBB-CCCCC-DDDDD-EEEEE")
                .status(LicenseStatus.ACTIVE)
                .build();
        OrderItem item = OrderItem.builder()
                .productId(productId)
                .sellerId(sellerId)
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(1)
                .productName("Asset Pack")
                .licenseKey(license)
                .build();
        Order order = Order.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .status(OrderStatus.PAID)
                .subtotal(new BigDecimal("100000"))
                .platformFee(new BigDecimal("10000"))
                .discount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("110000"))
                .items(List.of(item))
                .build();
        Page<Order> page = new PageImpl<>(List.of(order));
        when(orderRepository.findByUserIdAndStatusWithItems(eq(userId), eq(OrderStatus.PAID), any(Pageable.class))).thenReturn(page);

        Page<OrderResponse> result = checkoutService.getOrdersByUser(userId, 0, 10, OrderStatus.PAID);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getLicenses()).hasSize(1);
        assertThat(result.getContent().get(0).getOrderItems()).hasSize(1);
        verify(orderRepository).findByUserIdAndStatusWithItems(eq(userId), eq(OrderStatus.PAID), any(Pageable.class));
        verify(orderRepository, never()).findByUserIdWithItems(anyString(), any());
    }
}

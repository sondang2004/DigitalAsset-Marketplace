package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.Payment;
import com.digitalasset.payment_service.domain.entity.RefundRequest;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.domain.enums.PaymentProvider;
import com.digitalasset.payment_service.domain.enums.PaymentStatus;
import com.digitalasset.payment_service.domain.enums.RefundStatus;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.RefundRequestResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.PaymentRepository;
import com.digitalasset.payment_service.repository.RefundRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefundAdminServiceTest {

    @Mock
    private RefundRequestRepository refundRequestRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private StripeIntegrationService stripeIntegrationService;

    @Mock
    private UserServiceClient userServiceClient;

    @InjectMocks
    private RefundAdminService refundAdminService;

    private final String adminId = "admin-123";

    @Test
    void getPendingRefunds_ShouldMapUserInfoWhenAvailable() {
        UUID userId = UUID.randomUUID();
        Order order = Order.builder()
                .id(UUID.randomUUID())
                .userId(userId.toString())
                .totalAmount(new BigDecimal("100000"))
                .status(OrderStatus.PAID)
                .build();
        RefundRequest refund = RefundRequest.builder()
                .id(UUID.randomUUID())
                .order(order)
                .userId(userId.toString())
                .reason("Wrong item")
                .status(RefundStatus.PENDING)
                .build();
        UserInfoResponse userInfo = UserInfoResponse.builder()
                .email("buyer@example.com")
                .firstName("Buyer")
                .lastName("One")
                .build();
        PageRequest pageable = PageRequest.of(0, 10);
        when(refundRequestRepository.findByStatus(RefundStatus.PENDING, pageable))
                .thenReturn(new PageImpl<>(List.of(refund)));
        when(userServiceClient.getUserInfo(userId)).thenReturn(ApiResponse.success(userInfo));

        Page<RefundRequestResponse> result = refundAdminService.getRefunds(RefundStatus.PENDING, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUserEmail()).isEqualTo("buyer@example.com");
        assertThat(result.getContent().get(0).getUserName()).isEqualTo("Buyer One");
    }

    @Test
    void approveRefund_WhenValid_ShouldRefundAndUpdateEntities() {
        UUID refundId = UUID.randomUUID();
        Order order = Order.builder()
                .id(UUID.randomUUID())
                .status(OrderStatus.PAID)
                .totalAmount(new BigDecimal("100000"))
                .build();
        Payment payment = Payment.builder()
                .order(order)
                .provider(PaymentProvider.STRIPE)
                .providerTransactionId("pi_123")
                .amount(new BigDecimal("100000"))
                .status(PaymentStatus.SUCCESS)
                .build();
        RefundRequest refund = RefundRequest.builder()
                .id(refundId)
                .order(order)
                .reason("Duplicate")
                .status(RefundStatus.PENDING)
                .build();
        when(refundRequestRepository.findById(refundId)).thenReturn(Optional.of(refund));
        when(paymentRepository.findByOrderId(order.getId())).thenReturn(Optional.of(payment));

        refundAdminService.approveRefund(refundId, adminId);

        verify(stripeIntegrationService).refundPayment("pi_123", new BigDecimal("100000"), "Duplicate");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(refund.getStatus()).isEqualTo(RefundStatus.APPROVED);
        assertThat(refund.getResolvedBy()).isEqualTo(adminId);
        assertThat(refund.getResolvedAt()).isNotNull();
        verify(orderRepository).save(order);
        verify(paymentRepository).save(payment);
        verify(refundRequestRepository).save(refund);
    }

    @Test
    void approveRefund_WhenAlreadyProcessed_ShouldThrow() {
        UUID refundId = UUID.randomUUID();
        RefundRequest refund = RefundRequest.builder()
                .id(refundId)
                .status(RefundStatus.APPROVED)
                .build();
        when(refundRequestRepository.findById(refundId)).thenReturn(Optional.of(refund));

        assertThatThrownBy(() -> refundAdminService.approveRefund(refundId, adminId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already processed");

        verify(stripeIntegrationService, never()).refundPayment(anyString(), any(), any());
    }

    @Test
    void approveRefund_WhenOrderIsNotPaid_ShouldThrow() {
        UUID refundId = UUID.randomUUID();
        Order order = Order.builder()
                .id(UUID.randomUUID())
                .status(OrderStatus.PENDING)
                .build();
        RefundRequest refund = RefundRequest.builder()
                .id(refundId)
                .order(order)
                .status(RefundStatus.PENDING)
                .build();
        when(refundRequestRepository.findById(refundId)).thenReturn(Optional.of(refund));

        assertThatThrownBy(() -> refundAdminService.approveRefund(refundId, adminId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not in refundable state");
    }

    @Test
    void rejectRefund_WhenPending_ShouldMarkRejected() {
        UUID refundId = UUID.randomUUID();
        RefundRequest refund = RefundRequest.builder()
                .id(refundId)
                .status(RefundStatus.PENDING)
                .build();
        when(refundRequestRepository.findById(refundId)).thenReturn(Optional.of(refund));

        refundAdminService.rejectRefund(refundId, adminId, "Not eligible");

        assertThat(refund.getStatus()).isEqualTo(RefundStatus.REJECTED);
        assertThat(refund.getResolutionNote()).isEqualTo("Not eligible");
        assertThat(refund.getResolvedBy()).isEqualTo(adminId);
        assertThat(refund.getResolvedAt()).isNotNull();
        verify(refundRequestRepository).save(refund);
    }
}

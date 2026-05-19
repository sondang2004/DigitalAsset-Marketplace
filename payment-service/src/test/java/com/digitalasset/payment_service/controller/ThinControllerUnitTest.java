package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.RefundRequest;
import com.digitalasset.payment_service.domain.entity.WithdrawalRequest;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.domain.enums.RefundStatus;
import com.digitalasset.payment_service.dto.request.RefundRequestDto;
import com.digitalasset.payment_service.dto.request.RejectRefundRequest;
import com.digitalasset.payment_service.dto.response.AdminOrderListResponse;
import com.digitalasset.payment_service.dto.response.AdminOrderResponse;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.RefundRequestResponse;
import com.digitalasset.payment_service.dto.response.RevenueStatsResponse;
import com.digitalasset.payment_service.dto.response.SellerStatsResponse;
import com.digitalasset.payment_service.dto.response.TopSellerResponse;
import com.digitalasset.payment_service.dto.response.WithdrawalResponse;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.RefundRequestRepository;
import com.digitalasset.payment_service.service.AdminOrderService;
import com.digitalasset.payment_service.service.RefundAdminService;
import com.digitalasset.payment_service.service.SellerRevenueService;
import com.digitalasset.payment_service.service.SellerStatsService;
import com.digitalasset.payment_service.service.SellerTopSellersService;
import com.digitalasset.payment_service.service.SellerWithdrawalService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ThinControllerUnitTest {

    @Mock
    private AdminOrderService adminOrderService;

    @Mock
    private RefundAdminService refundAdminService;

    @Mock
    private SellerTopSellersService sellerTopSellersService;

    @Mock
    private SellerRevenueService sellerRevenueService;

    @Mock
    private SellerWithdrawalService sellerWithdrawalService;

    @Mock
    private SellerStatsService sellerStatsService;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RefundRequestRepository refundRequestRepository;

    @Mock
    private Jwt jwt;

    @Test
    void adminOrderController_ShouldDelegateListAndDetail() {
        AdminOrderController controller = new AdminOrderController(adminOrderService);
        UUID orderId = UUID.randomUUID();
        Page<AdminOrderListResponse> page = new PageImpl<>(List.of(AdminOrderListResponse.builder().id(orderId).build()));
        AdminOrderResponse detail = AdminOrderResponse.builder().id(orderId).build();
        when(adminOrderService.getAllOrders(eq(OrderStatus.PAID), any())).thenReturn(page);
        when(adminOrderService.getOrderById(orderId)).thenReturn(detail);

        ApiResponse<Page<AdminOrderListResponse>> listResponse =
                controller.getAllOrders(OrderStatus.PAID, 1, 5, "createdAt", "asc");
        ApiResponse<AdminOrderResponse> detailResponse = controller.getOrderById(orderId);

        assertThat(listResponse.getCode()).isEqualTo(200);
        assertThat(listResponse.getResult().getContent()).hasSize(1);
        assertThat(detailResponse.getResult().getId()).isEqualTo(orderId);
        verify(adminOrderService).getAllOrders(eq(OrderStatus.PAID), argThat(pageable ->
                pageable.getPageNumber() == 1 && pageable.getPageSize() == 5));
    }

    @Test
    void adminRefundController_ShouldDelegateGetRefundsApproveReject() {
        AdminRefundController controller = new AdminRefundController(refundAdminService);
        UUID refundId = UUID.randomUUID();
        PageRequest pageable = PageRequest.of(0, 10);
        when(jwt.getSubject()).thenReturn("admin-123");

        // Mock service.getRefunds (mới)
        Page<RefundRequestResponse> mockPage = new PageImpl<>(List.of(RefundRequestResponse.builder().id(refundId).build()));
        when(refundAdminService.getRefunds(any(), any(), any())).thenReturn(mockPage);

        // Gọi API mới với status PENDING, không search
        ApiResponse<Page<RefundRequestResponse>> response = controller.getRefunds(RefundStatus.PENDING, null, pageable);
        assertThat(response.getCode()).isEqualTo(200);
        assertThat(response.getResult().getContent()).hasSize(1);
        verify(refundAdminService).getRefunds(eq(RefundStatus.PENDING), isNull(), eq(pageable));

        // Test approve
        ApiResponse<Void> approved = controller.approveRefund(refundId, jwt);
        assertThat(approved.getMessage()).contains("approved");
        verify(refundAdminService).approveRefund(refundId, "admin-123");

        // Test reject
        RejectRefundRequest rejectRequest = new RejectRefundRequest();
        ApiResponse<Void> rejected = controller.rejectRefund(refundId, jwt, rejectRequest);
        assertThat(rejected.getMessage()).contains("rejected");
        verify(refundAdminService).rejectRefund(refundId, "admin-123", "No reason provided");
    }

    @Test
    void topSellersController_ShouldRouteSortsAndHandleErrors() {
        SellerTopSellersController controller = new SellerTopSellersController(sellerTopSellersService);
        TopSellerResponse seller = TopSellerResponse.builder().sellerId(UUID.randomUUID()).rank(1).build();
        when(sellerTopSellersService.getTopSellersBySales(3)).thenReturn(List.of(seller));
        when(sellerTopSellersService.getTopSellersByRating(3)).thenReturn(List.of(seller));
        when(sellerTopSellersService.getTopSellersByOrders(3)).thenReturn(List.of(seller));
        when(sellerTopSellersService.getTopSellersByEarnings(3)).thenReturn(List.of(seller));
        when(sellerTopSellersService.getTopSellersByEarnings(99)).thenThrow(new RuntimeException("down"));

        assertThat(controller.getTopSellers(3, "sales").getBody().getResult()).hasSize(1);
        assertThat(controller.getTopSellers(3, "rating").getBody().getResult()).hasSize(1);
        assertThat(controller.getTopSellers(3, "orders").getBody().getResult()).hasSize(1);
        assertThat(controller.getTopSellers(3, "earnings").getBody().getResult()).hasSize(1);
        assertThat(controller.getTopSellers(3, "unknown").getBody().getResult()).hasSize(1);
        assertThat(controller.getTopSellersBySales(3).getBody().getResult()).hasSize(1);
        assertThat(controller.getTopSellersByRating(3).getBody().getResult()).hasSize(1);
        assertThat(controller.getTopSellersByEarnings(99).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        when(sellerTopSellersService.getTopSellersBySales(99)).thenThrow(new RuntimeException("sales down"));
        when(sellerTopSellersService.getTopSellersByRating(99)).thenThrow(new RuntimeException("rating down"));
        assertThat(controller.getTopSellersBySales(99).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(controller.getTopSellersByRating(99).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void sellerRevenueController_ShouldAuthorizeAndHandleServiceErrors() {
        SellerRevenueController controller = new SellerRevenueController(sellerRevenueService);
        UUID sellerId = UUID.randomUUID();
        when(jwt.getSubject()).thenReturn(sellerId.toString());
        when(sellerRevenueService.getRevenueStats(eq(sellerId), eq("MONTH"), any(), any()))
                .thenReturn(RevenueStatsResponse.builder().totalRevenue(new BigDecimal("1000")).build());
        when(sellerRevenueService.getDailyRevenue(sellerId, 2026, 5)).thenThrow(new RuntimeException("daily down"));

        ResponseEntity<ApiResponse<RevenueStatsResponse>> ok =
                controller.getRevenueStats(sellerId, "MONTH", LocalDate.now(), LocalDate.now(), jwt);
        ResponseEntity<ApiResponse<List<com.digitalasset.payment_service.dto.response.DailyRevenueResponse>>> error =
                controller.getDailyRevenue(sellerId, 2026, 5, jwt);
        when(jwt.getSubject()).thenReturn(UUID.randomUUID().toString());
        ResponseEntity<ApiResponse<RevenueStatsResponse>> forbidden =
                controller.getRevenueStats(sellerId, "MONTH", LocalDate.now(), LocalDate.now(), jwt);

        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void sellerWithdrawalAndStatsControllers_ShouldHandleForbiddenSuccessAndErrors() {
        SellerWithdrawalController withdrawalController = new SellerWithdrawalController(sellerWithdrawalService);
        SellerStatsController statsController = new SellerStatsController(sellerStatsService);
        UUID sellerId = UUID.randomUUID();
        WithdrawalRequest withdrawalRequest = WithdrawalRequest.builder().amount(new BigDecimal("50000")).build();
        when(jwt.getSubject()).thenReturn(sellerId.toString());
        when(sellerWithdrawalService.requestWithdrawal(eq(sellerId), any())).thenReturn(WithdrawalResponse.builder().amount(new BigDecimal("50000")).build());
        when(sellerWithdrawalService.getWithdrawalHistory(eq(sellerId), any())).thenReturn(Page.empty());
        when(sellerStatsService.getSellerStats(sellerId)).thenReturn(SellerStatsResponse.builder().totalOrders(1L).build());

        assertThat(withdrawalController.requestWithdrawal(sellerId, withdrawalRequest, jwt).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(withdrawalController.getWithdrawalHistory(sellerId, PageRequest.of(0, 10), jwt).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(statsController.getSellerStats(sellerId, jwt).getStatusCode()).isEqualTo(HttpStatus.OK);

        when(jwt.getSubject()).thenReturn(UUID.randomUUID().toString());
        assertThat(withdrawalController.requestWithdrawal(sellerId, withdrawalRequest, jwt).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(statsController.getSellerStats(sellerId, jwt).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void refundController_ShouldCreateRefundForEligibleOrder() {
        RefundController controller = new RefundController(refundRequestRepository, orderRepository);
        UUID orderId = UUID.randomUUID();
        RefundRequestDto request = new RefundRequestDto(orderId, "Not satisfied");
        Order order = Order.builder()
                .id(orderId)
                .userId("user-123")
                .status(OrderStatus.PAID)
                .createdAt(LocalDateTime.now().minusDays(5))
                .build();
        when(jwt.getSubject()).thenReturn("user-123");
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(refundRequestRepository.existsByOrderIdAndStatusNot(orderId, RefundStatus.REJECTED)).thenReturn(false);

        ApiResponse<String> response = controller.requestRefund(request, jwt);

        assertThat(response.getCode()).isEqualTo(200);
        ArgumentCaptor<RefundRequest> captor = ArgumentCaptor.forClass(RefundRequest.class);
        verify(refundRequestRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(RefundStatus.PENDING);
        assertThat(captor.getValue().getReason()).isEqualTo("Not satisfied");
    }

    @Test
    void refundController_ShouldRejectInvalidRefundRequests() {
        RefundController controller = new RefundController(refundRequestRepository, orderRepository);
        UUID orderId = UUID.randomUUID();
        when(jwt.getSubject()).thenReturn("user-123");
        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.requestRefund(new RefundRequestDto(orderId, "reason"), jwt))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Order not found");

        Order otherUserOrder = Order.builder().id(orderId).userId("other").status(OrderStatus.PAID).createdAt(LocalDateTime.now()).build();
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(otherUserOrder));
        assertThatThrownBy(() -> controller.requestRefund(new RefundRequestDto(orderId, "reason"), jwt))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unauthorized");

        Order pendingOrder = Order.builder().id(orderId).userId("user-123").status(OrderStatus.PENDING).createdAt(LocalDateTime.now()).build();
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));
        assertThatThrownBy(() -> controller.requestRefund(new RefundRequestDto(orderId, "reason"), jwt))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not eligible");

        Order expiredOrder = Order.builder().id(orderId).userId("user-123").status(OrderStatus.PAID).createdAt(LocalDateTime.now().minusDays(31)).build();
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(expiredOrder));
        assertThatThrownBy(() -> controller.requestRefund(new RefundRequestDto(orderId, "reason"), jwt))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expired");

        Order alreadyRequested = Order.builder().id(orderId).userId("user-123").status(OrderStatus.PAID).createdAt(LocalDateTime.now()).build();
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(alreadyRequested));
        when(refundRequestRepository.existsByOrderIdAndStatusNot(orderId, RefundStatus.REJECTED)).thenReturn(true);
        assertThatThrownBy(() -> controller.requestRefund(new RefundRequestDto(orderId, "reason"), jwt))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already been submitted");
    }
}

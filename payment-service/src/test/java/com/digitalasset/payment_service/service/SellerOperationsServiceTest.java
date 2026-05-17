package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.entity.SellerActivityLog;
import com.digitalasset.payment_service.domain.entity.SellerStats;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.SellerActivityResponse;
import com.digitalasset.payment_service.dto.response.SellerOrderResponse;
import com.digitalasset.payment_service.dto.response.TopSellerResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import com.digitalasset.payment_service.repository.SellerActivityLogRepository;
import com.digitalasset.payment_service.repository.SellerStatsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerOperationsServiceTest {

    @Mock
    private SellerActivityLogRepository activityLogRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PlatformFeeService platformFeeService;

    @Mock
    private UserServiceClient userServiceClient;

    @Mock
    private SellerStatsRepository sellerStatsRepository;

    @InjectMocks
    private SellerActivityService sellerActivityService;

    @InjectMocks
    private SellerOrderService sellerOrderService;

    @InjectMocks
    private SellerStatsUpdateService sellerStatsUpdateService;

    @InjectMocks
    private SellerTopSellersService sellerTopSellersService;

    private final UUID sellerId = UUID.randomUUID();

    @Test
    void getSellerActivities_WithType_ShouldFilterAndMapResponses() {
        SellerActivityLog log = SellerActivityLog.builder()
                .id(UUID.randomUUID())
                .sellerId(sellerId)
                .type("ORDER")
                .title("New order")
                .description("Order received")
                .amount(new BigDecimal("100000"))
                .status("SUCCESS")
                .referenceId(UUID.randomUUID().toString())
                .createdAt(LocalDateTime.now())
                .build();
        PageRequest pageable = PageRequest.of(0, 10);
        when(activityLogRepository.findBySellerIdAndTypeOrderByCreatedAtDesc(sellerId, "ORDER", pageable))
                .thenReturn(new PageImpl<>(List.of(log)));

        Page<SellerActivityResponse> result = sellerActivityService.getSellerActivities(sellerId, "ORDER", pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getType()).isEqualTo("ORDER");
        assertThat(result.getContent().get(0).getAmount()).isEqualByComparingTo("100000");
    }

    @Test
    void activityLogMethods_ShouldPersistExpectedActivityTypes() {
        UUID refId = UUID.randomUUID();

        sellerActivityService.logNewOrder(sellerId, refId, UUID.randomUUID(), new BigDecimal("100000"));
        sellerActivityService.logProductApproved(sellerId, refId, "Asset Pack");
        sellerActivityService.logNewReview(sellerId, refId, 5, "This is a long review comment that should be truncated after fifty characters.");
        sellerActivityService.logWithdrawal(sellerId, refId, new BigDecimal("50000"), "COMPLETED");

        ArgumentCaptor<SellerActivityLog> captor = ArgumentCaptor.forClass(SellerActivityLog.class);
        verify(activityLogRepository, times(4)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(SellerActivityLog::getType)
                .containsExactly("ORDER", "PRODUCT_APPROVED", "REVIEW", "WITHDRAWAL");
        assertThat(captor.getAllValues().get(2).getDescription()).endsWith("...");
        assertThat(captor.getAllValues().get(3).getStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void getSellerOrders_ShouldMapBuyerInfoAndAmounts() {
        UUID buyerId = UUID.randomUUID();
        Order order = Order.builder()
                .id(UUID.randomUUID())
                .userId(buyerId.toString())
                .status(OrderStatus.PAID)
                .createdAt(LocalDateTime.now())
                .build();
        OrderItem item = OrderItem.builder()
                .order(order)
                .productId(UUID.randomUUID())
                .sellerId(sellerId)
                .productName("Asset Pack")
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(1)
                .build();
        PageRequest pageable = PageRequest.of(0, 10);
        when(orderItemRepository.findBySellerId(sellerId, pageable)).thenReturn(new PageImpl<>(List.of(item)));
        when(platformFeeService.getCurrentCommissionRate()).thenReturn(new BigDecimal("0.10"));
        when(userServiceClient.getUserInfo(buyerId)).thenReturn(ApiResponse.success(UserInfoResponse.builder()
                .firstName("Buyer")
                .lastName("One")
                .email("buyer@example.com")
                .build()));

        Page<SellerOrderResponse> result = sellerOrderService.getSellerOrders(sellerId, "", pageable);

        SellerOrderResponse response = result.getContent().get(0);
        assertThat(response.getBuyerName()).isEqualTo("Buyer One");
        assertThat(response.getPlatformFee()).isEqualByComparingTo("10000.00");
        assertThat(response.getNetAmount()).isEqualByComparingTo("90000.00");
        verify(orderItemRepository).findBySellerId(sellerId, pageable);
    }

    @Test
    void getSellerOrders_WhenUserLookupFails_ShouldUseBuyerFallback() {
        Order order = Order.builder().id(UUID.randomUUID()).userId(UUID.randomUUID().toString()).status(OrderStatus.PAID).build();
        OrderItem item = OrderItem.builder()
                .order(order)
                .productId(UUID.randomUUID())
                .sellerId(sellerId)
                .productName("Asset Pack")
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(1)
                .build();
        PageRequest pageable = PageRequest.of(0, 10);
        when(orderItemRepository.findBySellerIdAndOrderStatus(sellerId, "PAID", pageable)).thenReturn(new PageImpl<>(List.of(item)));
        when(platformFeeService.getCurrentCommissionRate()).thenReturn(new BigDecimal("0.10"));
        when(userServiceClient.getUserInfo(any(UUID.class))).thenThrow(new RuntimeException("down"));

        Page<SellerOrderResponse> result = sellerOrderService.getSellerOrders(sellerId, "PAID", pageable);

        assertThat(result.getContent().get(0).getBuyerName()).isNotBlank();
        assertThat(result.getContent().get(0).getBuyerEmail()).isEmpty();
    }

    @Test
    void updateSellerStatsForOrder_WhenPaid_ShouldUpdateEachSellerAndUniqueCustomers() {
        UUID secondSeller = UUID.randomUUID();
        Order order = Order.builder()
                .id(UUID.randomUUID())
                .userId("buyer-123")
                .status(OrderStatus.PAID)
                .items(List.of(
                        OrderItem.builder().sellerId(sellerId).priceAtPurchase(new BigDecimal("100000")).quantity(2).build(),
                        OrderItem.builder().sellerId(secondSeller).priceAtPurchase(new BigDecimal("50000")).quantity(1).build()
                ))
                .build();
        when(sellerStatsRepository.findBySellerId(sellerId)).thenReturn(Optional.of(SellerStats.builder()
                .sellerId(sellerId)
                .totalEarnings(new BigDecimal("10000"))
                .totalItemsSold(1L)
                .totalOrders(1L)
                .uniqueCustomers(0L)
                .averageRating(0.0)
                .totalReviews(0L)
                .build()));
        when(sellerStatsRepository.findBySellerId(secondSeller)).thenReturn(Optional.empty());
        when(sellerStatsRepository.countUniqueCustomersBySeller(any(UUID.class))).thenReturn(3L);

        sellerStatsUpdateService.updateSellerStatsForOrder(order);

        ArgumentCaptor<SellerStats> captor = ArgumentCaptor.forClass(SellerStats.class);
        verify(sellerStatsRepository, atLeast(4)).save(captor.capture());
        assertThat(captor.getAllValues()).anySatisfy(stats -> {
            assertThat(stats.getSellerId()).isEqualTo(sellerId);
            assertThat(stats.getTotalEarnings()).isEqualByComparingTo("210000");
            assertThat(stats.getTotalItemsSold()).isEqualTo(3);
            assertThat(stats.getTotalOrders()).isEqualTo(2);
        });
        assertThat(captor.getAllValues()).anySatisfy(stats -> assertThat(stats.getUniqueCustomers()).isEqualTo(3));
    }

    @Test
    void updateSellerStatsForOrder_WhenNotPaid_ShouldDoNothing() {
        Order order = Order.builder().id(UUID.randomUUID()).status(OrderStatus.PENDING).build();

        sellerStatsUpdateService.updateSellerStatsForOrder(order);

        verifyNoInteractions(sellerStatsRepository);
    }

    @Test
    void topSellers_ShouldMapUserInfoAndRank() {
        SellerStats stats = SellerStats.builder()
                .sellerId(sellerId)
                .totalItemsSold(10L)
                .totalEarnings(new BigDecimal("500000"))
                .totalOrders(4L)
                .uniqueCustomers(3L)
                .averageRating(4.5)
                .totalReviews(8L)
                .build();
        when(sellerStatsRepository.findAllByOrderByTotalEarningsDesc(any()))
                .thenReturn(new PageImpl<>(List.of(stats)));
        when(userServiceClient.getUserInfo(sellerId)).thenReturn(ApiResponse.success(UserInfoResponse.builder()
                .username("seller")
                .firstName("Seller")
                .lastName("One")
                .avatar("avatar.png")
                .build()));

        List<TopSellerResponse> result = sellerTopSellersService.getTopSellersByEarnings(5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Seller One");
        assertThat(result.get(0).getRank()).isEqualTo(1);
        assertThat(result.get(0).getTotalEarnings()).isEqualByComparingTo("500000");
    }

    @Test
    void topSellers_WhenEmpty_ShouldReturnEmptyList() {
        when(sellerStatsRepository.findAllByOrderByTotalItemsSoldDesc(any())).thenReturn(Page.empty());

        List<TopSellerResponse> result = sellerTopSellersService.getTopSellersBySales(5);

        assertThat(result).isEmpty();
    }
}

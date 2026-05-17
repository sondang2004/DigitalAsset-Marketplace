package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.Projection.OrderStatsProjection;
import com.digitalasset.payment_service.dto.response.DailyRevenueResponse;
import com.digitalasset.payment_service.dto.response.OrderStatsResponse;
import com.digitalasset.payment_service.dto.response.RevenueStatsAdminResponse;
import com.digitalasset.payment_service.dto.response.RevenueStatsResponse;
import com.digitalasset.payment_service.dto.response.SellerStatsResponse;
import com.digitalasset.payment_service.dto.response.TopProductResponse;
import com.digitalasset.payment_service.repository.OrderItemRepository;
import com.digitalasset.payment_service.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RevenueAndStatsServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @InjectMocks
    private SellerRevenueService sellerRevenueService;

    @InjectMocks
    private AdminRevenueService adminRevenueService;

    @InjectMocks
    private SellerStatsService sellerStatsService;

    @InjectMocks
    private TopProductsService topProductsService;

    @InjectMocks
    private SellerTopProductsService sellerTopProductsService;

    @InjectMocks
    private OrderStatsService orderStatsService;

    private final UUID sellerId = UUID.randomUUID();

    @Test
    void getRevenueStats_ShouldCalculateGrowthAndAverageOrderValue() {
        when(orderItemRepository.getTotalEarningsBySellerAndDateRange(eq(sellerId), any(), any()))
                .thenReturn(new BigDecimal("200000"))
                .thenReturn(new BigDecimal("100000"));
        when(orderItemRepository.countDistinctOrdersBySellerAndDateRange(eq(sellerId), any(), any())).thenReturn(4L);
        when(orderItemRepository.countTotalItemsSoldBySellerAndDateRange(eq(sellerId), any(), any())).thenReturn(8L);
        when(orderItemRepository.countDistinctCustomersBySellerAndDateRange(eq(sellerId), any(), any())).thenReturn(3L);

        RevenueStatsResponse result = sellerRevenueService.getRevenueStats(
                sellerId, "CUSTOM", LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 10));

        assertThat(result.getTotalRevenue()).isEqualByComparingTo("200000");
        assertThat(result.getPreviousPeriodRevenue()).isEqualByComparingTo("100000");
        assertThat(result.getGrowthPercentage()).isEqualByComparingTo("100.0000");
        assertThat(result.getAverageOrderValue()).isEqualByComparingTo("50000.00");
        assertThat(result.getTotalItemsSold()).isEqualTo(8);
        assertThat(result.getUniqueCustomers()).isEqualTo(3);
    }

    @Test
    void getDailyRevenue_ShouldReturnEveryDayInMonth() {
        when(orderItemRepository.getTotalEarningsBySellerAndDateRange(eq(sellerId), any(), any())).thenReturn(BigDecimal.ZERO);
        when(orderItemRepository.countDistinctOrdersBySellerAndDateRange(eq(sellerId), any(), any())).thenReturn(0L);

        List<DailyRevenueResponse> result = sellerRevenueService.getDailyRevenue(sellerId, 2026, 2);

        assertThat(result).hasSize(28);
        assertThat(result.get(0).getDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(result.get(27).getDate()).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    void adminRevenueStats_ShouldDefaultNullRepositoryValuesToZero() {
        when(orderRepository.getTotalPlatformFeeByStatus(OrderStatus.PAID)).thenReturn(null);
        when(orderRepository.countByStatus(OrderStatus.PAID)).thenReturn(null);
        when(orderItemRepository.countTotalItemsSoldByStatus(OrderStatus.PAID)).thenReturn(null);

        RevenueStatsAdminResponse result = adminRevenueService.getRevenueStats();

        assertThat(result.getTotalRevenue()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getTotalOrders()).isZero();
        assertThat(result.getTotalItemsSold()).isZero();
    }

    @Test
    void adminDailyRevenue_ShouldFillMissingDatesWithZero() {
        when(orderRepository.getDailyPlatformFee(eq(OrderStatus.PAID), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Arrays.<Object[]>asList(new Object[]{Date.valueOf("2026-05-02"), new BigDecimal("10000"), 2L}));

        List<DailyRevenueResponse> result = adminRevenueService.getDailyRevenue(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 3));

        assertThat(result).hasSize(3);
        assertThat(result).anySatisfy(day -> {
            assertThat(day.getDate()).isEqualTo(LocalDate.of(2026, 5, 2));
            assertThat(day.getRevenue()).isEqualByComparingTo("10000");
            assertThat(day.getOrderCount()).isEqualTo(2);
        });
        assertThat(result).anySatisfy(day -> {
            assertThat(day.getDate()).isEqualTo(LocalDate.of(2026, 5, 1));
            assertThat(day.getRevenue()).isEqualByComparingTo(BigDecimal.ZERO);
        });
    }

    @Test
    void sellerStats_ShouldCalculateAverageAndDefaultNulls() {
        when(orderItemRepository.countTotalItemsSoldBySeller(sellerId)).thenReturn(null);
        when(orderItemRepository.getTotalEarningsBySeller(sellerId)).thenReturn(new BigDecimal("90000"));
        when(orderRepository.countOrdersBySeller(sellerId, OrderStatus.PAID)).thenReturn(3L);
        when(orderRepository.countDistinctCustomersBySeller(sellerId, OrderStatus.PAID)).thenReturn(2L);

        SellerStatsResponse result = sellerStatsService.getSellerStats(sellerId);

        assertThat(result.getTotalItemSold()).isZero();
        assertThat(result.getTotalEarnings()).isEqualByComparingTo("90000");
        assertThat(result.getAverageOrderValue()).isEqualByComparingTo("30000.00");
        assertThat(result.getUniqueCustomers()).isEqualTo(2);
    }

    @Test
    void topProducts_ShouldMapNullAggregatesToZeroAndRankRows() {
        UUID firstProduct = UUID.randomUUID();
        UUID secondProduct = UUID.randomUUID();
        when(orderItemRepository.findTopSellingProducts(any(Pageable.class)))
                .thenReturn(List.of(
                        new Object[]{firstProduct, 4L, new BigDecimal("400000")},
                        new Object[]{secondProduct, null, null}
                ));

        List<TopProductResponse> result = topProductsService.getTopSellingProducts(2);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getRank()).isEqualTo(1);
        assertThat(result.get(0).getTotalRevenue()).isEqualByComparingTo("400000");
        assertThat(result.get(1).getTotalQuantitySold()).isZero();
        assertThat(result.get(1).getTotalRevenue()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void sellerTopProducts_ShouldUseDateRangeForPeriodAndCalculateAveragePrice() {
        UUID productId = UUID.randomUUID();
        when(orderItemRepository.findTopSellingProductsBySellerAndDateRange(eq(sellerId), any(), any(), eq(5)))
                .thenReturn(Arrays.<Object[]>asList(new Object[]{productId, "Asset Pack", 4L, new BigDecimal("100000")}));

        List<TopProductResponse> result = sellerTopProductsService.getTopProducts(sellerId, 5, "THIS_WEEK");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProductTitle()).isEqualTo("Asset Pack");
        assertThat(result.get(0).getAveragePrice()).isEqualByComparingTo("25000.00");
        verify(orderItemRepository).findTopSellingProductsBySellerAndDateRange(eq(sellerId), any(), any(), eq(5));
    }

    @Test
    void orderStats_ShouldDefaultNullProjectionValuesToZero() {
        OrderStatsProjection projection = mock(OrderStatsProjection.class);
        when(projection.getTotalOrders()).thenReturn(null);
        when(projection.getTotalSpent()).thenReturn(null);
        when(orderRepository.getOrderStatsByUserId("user-123")).thenReturn(projection);
        when(orderRepository.findFirstByUserIdOrderByCreatedAtDesc("user-123")).thenReturn(Optional.empty());
        when(orderItemRepository.countDistinctProductsByUserId("user-123")).thenReturn(2L);

        OrderStatsResponse result = orderStatsService.getUserOrderStats("user-123");

        assertThat(result.getTotalOrders()).isZero();
        assertThat(result.getTotalSpent()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getLastOrderDate()).isNull();
        assertThat(result.getDistinctProducts()).isEqualTo(2);
    }
}

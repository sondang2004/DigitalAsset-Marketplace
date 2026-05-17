package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.entity.SellerRevenue;
import com.digitalasset.payment_service.domain.enums.RevenueStatus;
import com.digitalasset.payment_service.repository.SellerRevenueRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RevenueDistributionServiceTest {

    @Mock
    private SellerRevenueRepository sellerRevenueRepository;

    @Mock
    private PlatformFeeService platformFeeService;

    @InjectMocks
    private RevenueDistributionService revenueDistributionService;

    @Test
    void distributeRevenue_ShouldSaveRevenueForEachOrderItem() {
        UUID sellerId = UUID.randomUUID();
        OrderItem item = OrderItem.builder()
                .sellerId(sellerId)
                .priceAtPurchase(new BigDecimal("100000"))
                .quantity(2)
                .build();
        when(platformFeeService.getCurrentCommissionRate()).thenReturn(new BigDecimal("0.10"));

        revenueDistributionService.distributeRevenue(List.of(item));

        ArgumentCaptor<SellerRevenue> revenueCaptor = ArgumentCaptor.forClass(SellerRevenue.class);
        verify(sellerRevenueRepository).save(revenueCaptor.capture());
        SellerRevenue revenue = revenueCaptor.getValue();
        assertThat(revenue.getSellerId()).isEqualTo(sellerId);
        assertThat(revenue.getGrossAmount()).isEqualByComparingTo("200000");
        assertThat(revenue.getPlatformFee()).isEqualByComparingTo("20000.00");
        assertThat(revenue.getNetEarnings()).isEqualByComparingTo("180000.00");
        assertThat(revenue.getStatus()).isEqualTo(RevenueStatus.CLEARED);
    }

    @Test
    void distributeRevenue_WhenRoundingOccurs_ShouldKeepAmountsEqualToGross() {
        OrderItem item = OrderItem.builder()
                .sellerId(UUID.randomUUID())
                .priceAtPurchase(new BigDecimal("100.01"))
                .quantity(1)
                .build();
        when(platformFeeService.getCurrentCommissionRate()).thenReturn(new BigDecimal("0.3333"));

        revenueDistributionService.distributeRevenue(List.of(item));

        ArgumentCaptor<SellerRevenue> revenueCaptor = ArgumentCaptor.forClass(SellerRevenue.class);
        verify(sellerRevenueRepository).save(revenueCaptor.capture());
        SellerRevenue revenue = revenueCaptor.getValue();
        assertThat(revenue.getPlatformFee().add(revenue.getNetEarnings())).isEqualByComparingTo(revenue.getGrossAmount());
    }
}

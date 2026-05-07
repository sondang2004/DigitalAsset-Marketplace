package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.entity.SellerRevenue;
import com.digitalasset.payment_service.domain.enums.RevenueStatus;
import com.digitalasset.payment_service.repository.SellerRevenueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RevenueDistributionService {

    private final SellerRevenueRepository sellerRevenueRepository;
    private final PlatformFeeService platformFeeService;
//    private static final BigDecimal PLATFORM_FEE_PERCENTAGE = new BigDecimal("0.10");
//    private static final BigDecimal SELLER_EARNINGS_PERCENTAGE = new BigDecimal("0.90");

    @Transactional
    public void distributeRevenue(List<OrderItem> items) {
        BigDecimal platformFeeRate = platformFeeService.getCurrentCommissionRate();
        BigDecimal sellerEarningsRate = BigDecimal.ONE.subtract(platformFeeRate);

        for (OrderItem item : items) {
            BigDecimal quantity = new BigDecimal(item.getQuantity().toString());
            BigDecimal grossAmount = item.getPriceAtPurchase().multiply(quantity);

            BigDecimal platformFee = grossAmount.multiply(platformFeeRate).setScale(2, RoundingMode.HALF_EVEN);
            BigDecimal netEarnings = grossAmount.multiply(sellerEarningsRate).setScale(2, RoundingMode.HALF_EVEN);

            // Adjust for rounding differences to strictly equal grossAmount
            if (platformFee.add(netEarnings).compareTo(grossAmount) != 0) {
                netEarnings = grossAmount.subtract(platformFee);
            }

            SellerRevenue revenue = SellerRevenue.builder()
                    .sellerId(item.getSellerId())
                    .orderItem(item)
                    .grossAmount(grossAmount)
                    .platformFee(platformFee)
                    .netEarnings(netEarnings)
                    .status(RevenueStatus.CLEARED)
                    .build();

            sellerRevenueRepository.save(revenue);
        }
    }
}

package com.digitalasset.payment_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueStatsResponse {
    private BigDecimal totalRevenue;
    private BigDecimal previousPeriodRevenue;
    private BigDecimal growthPercentage;
    private BigDecimal averageOrderValue;
    private Long totalOrders;
    private Long totalItemsSold;
    private Long uniqueCustomers;
}

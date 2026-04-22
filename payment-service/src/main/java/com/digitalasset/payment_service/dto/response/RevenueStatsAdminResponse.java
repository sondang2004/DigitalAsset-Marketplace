package com.digitalasset.payment_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class RevenueStatsAdminResponse {
    private BigDecimal totalRevenue;
    private Long totalOrders;
    private Long totalItemsSold;
}

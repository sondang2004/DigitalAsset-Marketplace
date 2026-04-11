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
public class SellerStatsResponse {
    private Long totalItemSold;
    private BigDecimal totalEarnings;
    private Long totalOrders;
    private BigDecimal averageOrderValue;
    private Long uniqueCustomers;
}

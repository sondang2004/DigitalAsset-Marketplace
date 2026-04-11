package com.digitalasset.payment_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopSellerResponse {
    private UUID sellerId;
    private String name;
    private String handle;
    private String avatar;
    private Long totalItemsSold;
    private BigDecimal totalEarnings;
    private Long totalOrders;
    private Long uniqueCustomers;
    private Double averageRating;
    private Long totalReviews;
    private Integer rank;
}

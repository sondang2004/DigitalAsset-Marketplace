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
public class TopProductResponse {
    private UUID productId;
    private String productTitle;
    private Long totalQuantitySold;
    private BigDecimal totalRevenue;
    private BigDecimal averagePrice;
    private String thumbnailUrl;
    private Integer rank;
}

package com.digitalasset.product_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationResponse {
    private UUID id;
    private String title;
    private BigDecimal price;
    private List<String> tags;
    private Double averageRating;
    private Long totalReviews;
    private String reason;
}

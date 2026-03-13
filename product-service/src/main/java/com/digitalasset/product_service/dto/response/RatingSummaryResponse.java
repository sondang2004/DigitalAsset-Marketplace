package com.digitalasset.product_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class RatingSummaryResponse {
    private double averageRating;
    private long totalReviews;
}

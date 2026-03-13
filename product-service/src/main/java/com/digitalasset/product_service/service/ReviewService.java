package com.digitalasset.product_service.service;

import com.digitalasset.product_service.dto.request.CreateReviewRequest;
import com.digitalasset.product_service.dto.response.RatingSummaryResponse;
import com.digitalasset.product_service.entity.Review;

import java.util.List;
import java.util.UUID;

public interface ReviewService {
    Review createReview(UUID productId, String userId, CreateReviewRequest request);
    List<Review> getReviews(UUID productId);
    RatingSummaryResponse getRatingSummary(UUID productId);
}

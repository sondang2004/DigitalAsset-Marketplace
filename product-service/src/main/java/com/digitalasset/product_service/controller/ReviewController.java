package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.request.CreateReviewRequest;
import com.digitalasset.product_service.dto.response.RatingSummaryResponse;
import com.digitalasset.product_service.entity.Review;
import com.digitalasset.product_service.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    @PostMapping("/{productId}/reviews")
    public Review createReview(
            @PathVariable UUID productId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody CreateReviewRequest request
    ) {
        String userId = jwt.getSubject();
        return reviewService.createReview(productId, userId, request);
    }

    @GetMapping("/{productId}/reviews")
    public List<Review> getReviews(@PathVariable UUID productId) {
        return reviewService.getReviews(productId);
    }

    @GetMapping("/{productId}/rating")
    public RatingSummaryResponse getRatingSummary(@PathVariable UUID productId) {
        return reviewService.getRatingSummary(productId);
    }
}

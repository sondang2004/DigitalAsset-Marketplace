package com.digitalasset.product_service.service.impl;

import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.dto.request.CreateReviewRequest;
import com.digitalasset.product_service.dto.response.RatingSummaryResponse;
import com.digitalasset.product_service.entity.Review;
import com.digitalasset.product_service.repository.ProductRepository;
import com.digitalasset.product_service.repository.ReviewRepository;
import com.digitalasset.product_service.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {
    private final ReviewRepository reviewRepository;
    private final PaymentServiceClient paymentServiceClient;
    private final ProductRepository productRepository;

    @Override
    public Review createReview(UUID productId, String userId, CreateReviewRequest request) {
        if (!productRepository.existsById(productId)) {
            throw new RuntimeException("Product not found");
        }

        boolean owned = paymentServiceClient.checkOwnership(productId, userId);

        if (!owned) {
            throw new RuntimeException("User has not purchased this product");
        }

        if (reviewRepository.existsByProductIdAndUserId(productId, userId)) {
            throw new RuntimeException("User already reviewed this product");
        }
        if (request.getRating() < 1 || request.getRating() > 5) {
            throw new RuntimeException("Rating must be between 1 and 5");
        }

        Review review = Review.builder()
                .productId(productId)
                .userId(userId)
                .rating(request.getRating())
                .comment(request.getComment())
                .verifiedPurchase(true)
                .createdAt(LocalDateTime.now())
                .build();

        return reviewRepository.save(review);
    }

    @Override
    public List<Review> getReviews(UUID productId) {
        return reviewRepository.findByProductId(productId);
    }

    @Override
    public RatingSummaryResponse getRatingSummary(UUID productId) {

        Double avg = reviewRepository.getAverageRating(productId);
        Long count = reviewRepository.countReviews(productId);

        return new RatingSummaryResponse(
                avg == null ? 0 : avg,
                count == null ? 0 : count
        );
    }
}

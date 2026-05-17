package com.digitalasset.product_service.service;

import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.dto.request.CreateReviewRequest;
import com.digitalasset.product_service.dto.response.RatingSummaryResponse;
import com.digitalasset.product_service.entity.Review;
import com.digitalasset.product_service.repository.ProductRepository;
import com.digitalasset.product_service.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    @Mock private ReviewRepository reviewRepository;
    @Mock private PaymentServiceClient paymentServiceClient;
    @Mock private ProductRepository productRepository;
    @InjectMocks private ReviewServiceImpl reviewService;

    private UUID productId;
    private String userId;
    private CreateReviewRequest request;

    @BeforeEach
    void setUp() {
        productId = UUID.randomUUID();
        userId = "user123";
        request = new CreateReviewRequest();
        request.setRating(5);
        request.setComment("Great product!");
    }

    @Test
    void createReview_Success() {
        when(productRepository.existsById(productId)).thenReturn(true);
        when(paymentServiceClient.checkOwnership(productId, userId)).thenReturn(true);
        when(reviewRepository.existsByProductIdAndUserId(productId, userId)).thenReturn(false);
        Review saved = Review.builder().id(UUID.randomUUID()).build();
        when(reviewRepository.save(any(Review.class))).thenReturn(saved);

        Review result = reviewService.createReview(productId, userId, request);

        assertThat(result).isNotNull();
        ArgumentCaptor<Review> captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).save(captor.capture());
        Review captured = captor.getValue();
        assertThat(captured.getProductId()).isEqualTo(productId);
        assertThat(captured.getUserId()).isEqualTo(userId);
        assertThat(captured.getRating()).isEqualTo(5);
        assertThat(captured.getComment()).isEqualTo("Great product!");
        assertThat(captured.isVerifiedPurchase()).isTrue();
        assertThat(captured.getCreatedAt()).isNotNull();
    }

    @Test
    void createReview_ProductNotFound_Throws() {
        when(productRepository.existsById(productId)).thenReturn(false);
        assertThatThrownBy(() -> reviewService.createReview(productId, userId, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Product not found");
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void createReview_UserNotOwned_Throws() {
        when(productRepository.existsById(productId)).thenReturn(true);
        when(paymentServiceClient.checkOwnership(productId, userId)).thenReturn(false);
        assertThatThrownBy(() -> reviewService.createReview(productId, userId, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("has not purchased");
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void createReview_AlreadyReviewed_Throws() {
        when(productRepository.existsById(productId)).thenReturn(true);
        when(paymentServiceClient.checkOwnership(productId, userId)).thenReturn(true);
        when(reviewRepository.existsByProductIdAndUserId(productId, userId)).thenReturn(true);
        assertThatThrownBy(() -> reviewService.createReview(productId, userId, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("already reviewed");
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void createReview_InvalidRating_Throws() {
        request.setRating(0);

        when(productRepository.existsById(productId)).thenReturn(true);
        when(paymentServiceClient.checkOwnership(productId, userId)).thenReturn(true);
        when(reviewRepository.existsByProductIdAndUserId(productId, userId)).thenReturn(false);

        assertThatThrownBy(() -> reviewService.createReview(productId, userId, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Rating must be between 1 and 5");

        verify(reviewRepository, never()).save(any());
    }

    @Test
    void getReviews_ReturnsList() {
        List<Review> expected = List.of(Review.builder().build());
        when(reviewRepository.findByProductId(productId)).thenReturn(expected);
        List<Review> result = reviewService.getReviews(productId);
        assertThat(result).isSameAs(expected);
    }

    @Test
    void getRatingSummary_WithData_ReturnsSummary() {
        when(reviewRepository.getAverageRating(productId)).thenReturn(4.5);
        when(reviewRepository.countReviews(productId)).thenReturn(10L);
        RatingSummaryResponse response = reviewService.getRatingSummary(productId);
        assertThat(response.getAverageRating()).isEqualTo(4.5);
        assertThat(response.getTotalReviews()).isEqualTo(10L);
    }

    @Test
    void getRatingSummary_WithNullValues_ReturnsZero() {
        when(reviewRepository.getAverageRating(productId)).thenReturn(null);
        when(reviewRepository.countReviews(productId)).thenReturn(null);
        RatingSummaryResponse response = reviewService.getRatingSummary(productId);
        assertThat(response.getAverageRating()).isEqualTo(0.0);
        assertThat(response.getTotalReviews()).isEqualTo(0L);
    }
}
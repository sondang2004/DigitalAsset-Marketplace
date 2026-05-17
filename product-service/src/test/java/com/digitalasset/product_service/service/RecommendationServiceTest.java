package com.digitalasset.product_service.service;

import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.dto.response.*;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private PaymentServiceClient paymentServiceClient;

    @Mock
    private ReviewService reviewService;

    @InjectMocks
    private RecommendationService recommendationService;

    private Product product1;
    private Product product2;

    @BeforeEach
    void setUp() {
        product1 = Product.builder()
                .id(UUID.randomUUID())
                .title("Product 1")
                .price(BigDecimal.valueOf(10))
                .status(ProductStatus.APPROVED)
                .build();

        product2 = Product.builder()
                .id(UUID.randomUUID())
                .title("Product 2")
                .price(BigDecimal.valueOf(20))
                .status(ProductStatus.APPROVED)
                .build();
    }

    @Test
    void getPopularProducts_ReturnsProductsWithRatings() {

        when(productRepository.findByStatus(
                eq(ProductStatus.APPROVED),
                any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(product1, product2)));

        when(reviewService.getRatingSummary(product1.getId()))
                .thenReturn(new RatingSummaryResponse(4.5, 10L));

        when(reviewService.getRatingSummary(product2.getId()))
                .thenReturn(new RatingSummaryResponse(5.0, 20L));

        List<RecommendationResponse> result =
                recommendationService.getPopularProducts(2);

        assertThat(result).hasSize(2);

        assertThat(result.get(0).getAverageRating()).isEqualTo(4.5);
        assertThat(result.get(0).getTotalReviews()).isEqualTo(10);

        assertThat(result.get(1).getAverageRating()).isEqualTo(5.0);
        assertThat(result.get(1).getTotalReviews()).isEqualTo(20);

        assertThat(result.get(0).getReason())
                .isEqualTo("Attracting much attention");
    }

    @Test
    void getRecommendations_WhenUserHasPurchases_ExcludesPurchasedProducts() {

        UUID purchasedId = product1.getId();

        OrderHistoryDto.OrderItem item =
                new OrderHistoryDto.OrderItem();

        item.setProductId(purchasedId);

        OrderHistoryDto order = new OrderHistoryDto();
        order.setItems(List.of(item));

        ApiResponse<List<OrderHistoryDto>> response =
                ApiResponse.success(List.of(order));

        when(paymentServiceClient.getUserOrderHistory(
                eq("user1"),
                eq(0),
                eq(50)))
                .thenReturn(response);

        when(productRepository.findByStatus(
                eq(ProductStatus.APPROVED),
                any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(product1, product2)));

        when(reviewService.getRatingSummary(any()))
                .thenReturn(new RatingSummaryResponse(4.0, 5L));

        List<RecommendationResponse> result =
                recommendationService.getRecommendations("user1", 1);

        assertThat(result).hasSize(1);

        assertThat(result.get(0).getId())
                .isEqualTo(product2.getId());

        assertThat(result.get(0).getReason())
                .isEqualTo("Gợi ý dành cho bạn");
    }

    @Test
    void getRecommendations_WhenNoPurchaseHistory_ReturnsFeaturedReason() {

        ApiResponse<List<OrderHistoryDto>> response =
                ApiResponse.success(List.of());

        when(paymentServiceClient.getUserOrderHistory(
                anyString(),
                eq(0),
                eq(50)))
                .thenReturn(response);

        when(productRepository.findByStatus(
                eq(ProductStatus.APPROVED),
                any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(product1)));

        when(reviewService.getRatingSummary(any()))
                .thenReturn(new RatingSummaryResponse(5.0, 10L));

        List<RecommendationResponse> result =
                recommendationService.getRecommendations("user1", 1);

        assertThat(result).hasSize(1);

        assertThat(result.get(0).getReason())
                .isEqualTo("Sản phẩm nổi bật");
    }

    @Test
    void getRecommendations_WhenExceptionOccurs_FallbackToPopularProducts() {

        when(paymentServiceClient.getUserOrderHistory(
                anyString(),
                anyInt(),
                anyInt()))
                .thenThrow(new RuntimeException("Service down"));

        when(productRepository.findByStatus(
                eq(ProductStatus.APPROVED),
                any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(product1)));

        when(reviewService.getRatingSummary(any()))
                .thenReturn(new RatingSummaryResponse(5.0, 10L));

        List<RecommendationResponse> result =
                recommendationService.getRecommendations("user1", 1);

        assertThat(result).hasSize(1);

        assertThat(result.get(0).getReason())
                .isEqualTo("Attracting much attention");
    }

    @Test
    void getPopularProducts_WhenRatingFails_StillReturnsProducts() {

        when(productRepository.findByStatus(
                eq(ProductStatus.APPROVED),
                any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(product1)));

        when(reviewService.getRatingSummary(any()))
                .thenThrow(new RuntimeException("Rating failed"));

        List<RecommendationResponse> result =
                recommendationService.getPopularProducts(1);

        assertThat(result).hasSize(1);

        assertThat(result.get(0).getAverageRating())
                .isEqualTo(0.0);

        assertThat(result.get(0).getTotalReviews())
                .isEqualTo(0);
    }
}
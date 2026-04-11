package com.digitalasset.product_service.service;

import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.dto.response.OrderHistoryDto;
import com.digitalasset.product_service.dto.response.RatingSummaryResponse;
import com.digitalasset.product_service.dto.response.RecommendationResponse;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private final ProductRepository productRepository;
    private final PaymentServiceClient paymentServiceClient;
    private final ReviewService reviewService;  // THÊM ReviewService


    public List<RecommendationResponse> getRecommendations(String userId, int limit) {
        log.info("Getting recommendations for user: {}, limit: {}", userId, limit);

        try {
            // 1. Lấy lịch sử mua hàng từ Payment Service
            var response = paymentServiceClient.getUserOrderHistory(userId, 0, 50);
            List<OrderHistoryDto> orderHistory = response != null ? response.getResult() : null;

            // 2. Lấy các product IDs đã mua
            final Set<UUID> purchasedProductIds =
                    (orderHistory != null && !orderHistory.isEmpty())
                            ? orderHistory.stream()
                            .flatMap(order -> order.getItems().stream())
                            .map(OrderHistoryDto.OrderItem::getProductId)
                            .collect(Collectors.toSet())
                            : new HashSet<>();

            // 3. Lấy sản phẩm gợi ý (không bao gồm sản phẩm đã mua)
            Pageable pageable = PageRequest.of(0, limit * 2);
            List<Product> allProducts = productRepository.findByStatus(ProductStatus.APPROVED, pageable)
                    .getContent();

            List<Product> recommendedProducts = allProducts.stream()
                    .filter(p -> !purchasedProductIds.contains(p.getId()))
                    .limit(limit)
                    .collect(Collectors.toList());

            // 4. Nếu không đủ sản phẩm, lấy thêm
            if (recommendedProducts.size() < limit) {
                int needMore = limit - recommendedProducts.size();
                Pageable morePageable = PageRequest.of(0, needMore);
                List<Product> moreProducts = productRepository.findByStatus(ProductStatus.APPROVED, morePageable)
                        .getContent()
                        .stream()
                        .filter(p -> !recommendedProducts.contains(p))
                        .collect(Collectors.toList());
                recommendedProducts.addAll(moreProducts);
            }

            // 5. Lấy rating cho từng sản phẩm từ ReviewService
            Map<UUID, RatingSummaryResponse> ratingMap = fetchRatings(recommendedProducts);

            // 6. Xác định reason
            String reason = purchasedProductIds.isEmpty() ? "Sản phẩm nổi bật" : "Gợi ý dành cho bạn";

            return recommendedProducts.stream()
                    .map(product -> {
                        RatingSummaryResponse rating = ratingMap.get(product.getId());
                        return RecommendationResponse.builder()
                                .id(product.getId())
                                .title(product.getTitle())
                                .price(product.getPrice())
                                .tags(product.getTags() != null ? new ArrayList<>(product.getTags()) : null)
                                .averageRating(rating != null ? rating.getAverageRating() : 0.0)
                                .totalReviews(rating != null ? rating.getTotalReviews() : 0)
                                .reason(reason)
                                .build();
                    })
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("Error generating recommendations: {}", e.getMessage(), e);
            return getPopularProducts(limit);
        }
    }

    public List<RecommendationResponse> getPopularProducts(int limit) {
        log.info("Getting popular products, limit: {}", limit);

        Pageable pageable = PageRequest.of(0, limit);
        List<Product> products = productRepository.findByStatus(ProductStatus.APPROVED, pageable)
                .getContent();

        // Lấy rating cho từng sản phẩm
        Map<UUID, RatingSummaryResponse> ratingMap = fetchRatings(products);

        return products.stream()
                .map(product -> {
                    RatingSummaryResponse rating = ratingMap.get(product.getId());
                    return RecommendationResponse.builder()
                            .id(product.getId())
                            .title(product.getTitle())
                            .price(product.getPrice())
                            .tags(product.getTags() != null ? new ArrayList<>(product.getTags()) : null)
                            .averageRating(rating != null ? rating.getAverageRating() : 0.0)
                            .totalReviews(rating != null ? rating.getTotalReviews() : 0)
                            .reason("Attracting much attention")
                            .build();
                })
                .collect(Collectors.toList());
    }

    /**
     * Lấy rating cho danh sách sản phẩm
     */
    private Map<UUID, RatingSummaryResponse> fetchRatings(List<Product> products) {
        Map<UUID, RatingSummaryResponse> ratingMap = new ConcurrentHashMap<>();

        products.parallelStream().forEach(product -> {
            try {
                RatingSummaryResponse rating = reviewService.getRatingSummary(product.getId());
                if (rating != null) {
                    ratingMap.put(product.getId(), rating);
                }
            } catch (Exception e) {
                log.error("Failed to fetch rating for product: {}", product.getId(), e);
            }
        });

        return ratingMap;
    }
}

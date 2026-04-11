package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.UserServiceClient;
import com.digitalasset.payment_service.domain.entity.SellerStats;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.TopSellerResponse;
import com.digitalasset.payment_service.dto.response.UserInfoResponse;
import com.digitalasset.payment_service.repository.SellerStatsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerTopSellersService {
    private final SellerStatsRepository sellerStatsRepository;
    private final UserServiceClient userServiceClient;
    private final ExecutorService executor = Executors.newFixedThreadPool(10);

    /**
     * Lấy top sellers theo doanh thu
     */
    @Transactional(readOnly = true)
    public List<TopSellerResponse> getTopSellersByEarnings(int limit) {
        log.info("Getting top {} sellers by earnings", limit);

        Pageable pageable = PageRequest.of(0, limit);
        List<SellerStats> topSellers = sellerStatsRepository.findAllByOrderByTotalEarningsDesc(pageable)
                .getContent();

        return buildTopSellerResponses(topSellers);
    }

    /**
     * Lấy top sellers theo số lượng bán
     */
    @Transactional(readOnly = true)
    public List<TopSellerResponse> getTopSellersBySales(int limit) {
        log.info("Getting top {} sellers by sales", limit);

        Pageable pageable = PageRequest.of(0, limit);
        List<SellerStats> topSellers = sellerStatsRepository.findAllByOrderByTotalItemsSoldDesc(pageable)
                .getContent();

        return buildTopSellerResponses(topSellers);
    }

    /**
     * Lấy top sellers theo đánh giá
     */
    @Transactional(readOnly = true)
    public List<TopSellerResponse> getTopSellersByRating(int limit) {
        log.info("Getting top {} sellers by rating", limit);

        Pageable pageable = PageRequest.of(0, limit);
        List<SellerStats> topSellers = sellerStatsRepository.findAllByOrderByAverageRatingDesc(pageable)
                .getContent();

        return buildTopSellerResponses(topSellers);
    }

    /**
     * Lấy top sellers theo số đơn hàng
     */
    @Transactional(readOnly = true)
    public List<TopSellerResponse> getTopSellersByOrders(int limit) {
        log.info("Getting top {} sellers by orders", limit);

        Pageable pageable = PageRequest.of(0, limit);
        List<SellerStats> topSellers = sellerStatsRepository.findAllByOrderByTotalOrdersDesc(pageable)
                .getContent();

        return buildTopSellerResponses(topSellers);
    }

    /**
     * Xây dựng response với thông tin user
     */
    private List<TopSellerResponse> buildTopSellerResponses(List<SellerStats> statsList) {
        if (statsList.isEmpty()) {
            return new ArrayList<>();
        }

        // Lấy thông tin user cho tất cả seller
        List<CompletableFuture<TopSellerResponse>> futures = new ArrayList<>();

        for (int i = 0; i < statsList.size(); i++) {
            SellerStats stats = statsList.get(i);
            int rank = i + 1;

            CompletableFuture<TopSellerResponse> future = CompletableFuture.supplyAsync(() -> {
                try {
                    // Gọi sang user service để lấy thông tin
                    ApiResponse<UserInfoResponse> userResponse = userServiceClient.getUserInfo(stats.getSellerId());
                    UserInfoResponse user = userResponse != null && userResponse.getCode() == 200
                            ? userResponse.getResult()
                            : null;

                    return TopSellerResponse.builder()
                            .sellerId(stats.getSellerId())
                            .name(user != null ? user.getFirstName() + " " + user.getLastName() : "Unknown Seller")
                            .handle(user != null ? user.getUsername() : "unknown")
                            .avatar(user != null ? user.getAvatar() : null)
                            .totalItemsSold(stats.getTotalItemsSold())
                            .totalEarnings(stats.getTotalEarnings())
                            .totalOrders(stats.getTotalOrders())
                            .uniqueCustomers(stats.getUniqueCustomers())
                            .averageRating(stats.getAverageRating())
                            .totalReviews(stats.getTotalReviews())
                            .rank(rank)
                            .build();
                } catch (Exception e) {
                    log.error("Failed to fetch user info for seller: {}", stats.getSellerId(), e);
                    return TopSellerResponse.builder()
                            .sellerId(stats.getSellerId())
                            .name("Unknown Seller")
                            .handle("unknown")
                            .totalItemsSold(stats.getTotalItemsSold())
                            .totalEarnings(stats.getTotalEarnings())
                            .totalOrders(stats.getTotalOrders())
                            .uniqueCustomers(stats.getUniqueCustomers())
                            .rank(rank)
                            .build();
                }
            }, executor);

            futures.add(future);
        }

        // Đợi tất cả hoàn thành
        return futures.stream()
                .map(CompletableFuture::join)
                .collect(Collectors.toList());
    }
}

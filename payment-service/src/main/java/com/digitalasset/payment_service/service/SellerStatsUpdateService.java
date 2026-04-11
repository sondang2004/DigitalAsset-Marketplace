package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.entity.SellerStats;
import com.digitalasset.payment_service.repository.SellerStatsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SellerStatsUpdateService {
    private final SellerStatsRepository sellerStatsRepository;

    /**
     * Cập nhật thống kê seller khi có đơn hàng thành công
     */
    @Transactional
    public void updateSellerStatsForOrder(Order order) {
        if (order.getStatus() != com.digitalasset.payment_service.domain.enums.OrderStatus.PAID) {
            log.warn("Order {} is not PAID, skipping stats update", order.getId());
            return;
        }

        log.info("Updating seller stats for order: {}", order.getId());

        // Lấy tất cả seller IDs từ order items
        Set<UUID> sellerIds = new HashSet<>();
        for (OrderItem item : order.getItems()) {
            sellerIds.add(item.getSellerId());
        }

        // Cập nhật stats cho từng seller
        for (UUID sellerId : sellerIds) {
            updateSellerStats(sellerId, order);
        }

        // Cập nhật số lượng khách hàng duy nhất cho từng seller
        updateUniqueCustomers(sellerIds, order.getUserId());
    }

    /**
     * Cập nhật thống kê cho một seller
     */
    private void updateSellerStats(UUID sellerId, Order order) {
        // Tính tổng doanh thu và số lượng sản phẩm cho seller này trong order
        BigDecimal sellerEarnings = BigDecimal.ZERO;
        long sellerItemsSold = 0;

        for (OrderItem item : order.getItems()) {
            if (item.getSellerId().equals(sellerId)) {
                sellerEarnings = sellerEarnings.add(
                        item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity()))
                );
                sellerItemsSold += item.getQuantity();
            }
        }

        // Lấy hoặc tạo mới SellerStats
        SellerStats stats = sellerStatsRepository.findBySellerId(sellerId)
                .orElse(SellerStats.builder()
                        .sellerId(sellerId)
                        .totalItemsSold(0L)
                        .totalEarnings(BigDecimal.ZERO)
                        .totalOrders(0L)
                        .uniqueCustomers(0L)
                        .averageRating(0.0)
                        .totalReviews(0L)
                        .build());

        // Cập nhật stats
        stats.setTotalEarnings(stats.getTotalEarnings().add(sellerEarnings));
        stats.setTotalItemsSold(stats.getTotalItemsSold() + sellerItemsSold);
        stats.setTotalOrders(stats.getTotalOrders() + 1);

        sellerStatsRepository.save(stats);
        log.info("Updated seller stats for seller: {} - earnings: {}, items: {}, orders: {}",
                sellerId, sellerEarnings, sellerItemsSold, 1);
    }

    /**
     * Cập nhật số lượng khách hàng duy nhất cho các seller
     */
    private void updateUniqueCustomers(Set<UUID> sellerIds, String userId) {
        for (UUID sellerId : sellerIds) {
            // Đếm số lượng khách hàng duy nhất đã mua hàng của seller này
            Long uniqueCustomers = sellerStatsRepository.countUniqueCustomersBySeller(sellerId);

            SellerStats stats = sellerStatsRepository.findBySellerId(sellerId)
                    .orElse(SellerStats.builder()
                            .sellerId(sellerId)
                            .build());

            stats.setUniqueCustomers(uniqueCustomers);
            sellerStatsRepository.save(stats);

            log.info("Updated unique customers for seller: {} - count: {}", sellerId, uniqueCustomers);
        }
    }
}

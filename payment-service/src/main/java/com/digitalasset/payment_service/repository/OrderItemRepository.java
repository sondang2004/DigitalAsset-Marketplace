package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {
    List<OrderItem> findByOrderId(UUID orderId);
    @Query("SELECT COUNT(DISTINCT oi.productId) FROM OrderItem oi WHERE oi.order.userId = :userId AND oi.order.status = 'PAID'")
    long countDistinctProductsByUserId(@Param("userId") String userId);

    @Query("SELECT oi FROM OrderItem oi WHERE oi.order.userId = :userId AND oi.order.status = :status")
    Page<OrderItem> findByUserIdAndOrderStatus(@Param("userId") String userId,
                                               @Param("status") OrderStatus status,
                                               Pageable pageable);
    @Query("SELECT COALESCE(SUM(oi.quantity), 0) FROM OrderItem oi " +
            "JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' AND oi.sellerId = :sellerId")
    Long countTotalItemsSoldBySeller(@Param("sellerId") UUID sellerId);

    // Tính tổng doanh thu của seller từ các sản phẩm đã bán
    @Query("SELECT COALESCE(SUM(oi.priceAtPurchase * oi.quantity), 0) FROM OrderItem oi " +
            "JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' AND oi.sellerId = :sellerId")
    BigDecimal getTotalEarningsBySeller(@Param("sellerId") UUID sellerId);

    @Query("SELECT oi FROM OrderItem oi JOIN oi.order o WHERE oi.sellerId = :sellerId ORDER BY o.createdAt DESC")
    Page<OrderItem> findBySellerId(@Param("sellerId") UUID sellerId, Pageable pageable);

    @Query("SELECT oi FROM OrderItem oi JOIN oi.order o WHERE oi.sellerId = :sellerId AND o.status = :status ORDER BY o.createdAt DESC")
    Page<OrderItem> findBySellerIdAndOrderStatus(@Param("sellerId") UUID sellerId, @Param("status") String status, Pageable pageable);

    @Query("SELECT COALESCE(SUM(oi.priceAtPurchase * oi.quantity), 0) FROM OrderItem oi " +
            "JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' AND oi.sellerId = :sellerId " +
            "AND o.createdAt BETWEEN :startDate AND :endDate")
    BigDecimal getTotalEarningsBySellerAndDateRange(@Param("sellerId") UUID sellerId,
                                                    @Param("startDate") LocalDateTime startDate,
                                                    @Param("endDate") LocalDateTime endDate);

    @Query("SELECT COUNT(DISTINCT o.id) FROM OrderItem oi " +
            "JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' AND oi.sellerId = :sellerId " +
            "AND o.createdAt BETWEEN :startDate AND :endDate")
    Long countDistinctOrdersBySellerAndDateRange(@Param("sellerId") UUID sellerId,
                                                 @Param("startDate") LocalDateTime startDate,
                                                 @Param("endDate") LocalDateTime endDate);

    @Query("SELECT COALESCE(SUM(oi.quantity), 0) FROM OrderItem oi " +
            "JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' AND oi.sellerId = :sellerId " +
            "AND o.createdAt BETWEEN :startDate AND :endDate")
    Long countTotalItemsSoldBySellerAndDateRange(@Param("sellerId") UUID sellerId,
                                                 @Param("startDate") LocalDateTime startDate,
                                                 @Param("endDate") LocalDateTime endDate);

    @Query("SELECT COUNT(DISTINCT o.userId) FROM OrderItem oi " +
            "JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' AND oi.sellerId = :sellerId " +
            "AND o.createdAt BETWEEN :startDate AND :endDate")
    Long countDistinctCustomersBySellerAndDateRange(@Param("sellerId") UUID sellerId,
                                                    @Param("startDate") LocalDateTime startDate,
                                                    @Param("endDate") LocalDateTime endDate);

    @Query("SELECT oi.productId, oi.productName, SUM(oi.quantity), SUM(oi.priceAtPurchase * oi.quantity) " +
            "FROM OrderItem oi JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' AND oi.sellerId = :sellerId " +
            "GROUP BY oi.productId, oi.productName " +
            "ORDER BY SUM(oi.priceAtPurchase * oi.quantity) DESC")
    List<Object[]> findTopSellingProductsBySeller(@Param("sellerId") UUID sellerId, Pageable pageable);

    @Query("SELECT oi.productId, oi.productName, SUM(oi.quantity), SUM(oi.priceAtPurchase * oi.quantity) " +
            "FROM OrderItem oi " +
            "JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' AND oi.sellerId = :sellerId " +
            "AND o.createdAt BETWEEN :startDate AND :endDate " +
            "GROUP BY oi.productId, oi.productName " +
            "ORDER BY SUM(oi.priceAtPurchase * oi.quantity) DESC")
    List<Object[]> findTopSellingProductsBySellerAndDateRange(@Param("sellerId") UUID sellerId,
                                                              @Param("startDate") LocalDateTime startDate,
                                                              @Param("endDate") LocalDateTime endDate,
                                                              int limit);

    // Thêm method này vào OrderItemRepository
    @Query("SELECT oi.productId, SUM(oi.quantity), SUM(oi.priceAtPurchase * oi.quantity) " +
            "FROM OrderItem oi " +
            "JOIN Order o ON oi.order.id = o.id " +
            "WHERE o.status = 'PAID' " +
            "GROUP BY oi.productId " +
            "ORDER BY SUM(oi.priceAtPurchase * oi.quantity) DESC")
    List<Object[]> findTopSellingProducts(Pageable pageable);

    @Query("SELECT COALESCE(SUM(oi.quantity), 0) FROM OrderItem oi JOIN oi.order o WHERE o.status = :status")
    Long countTotalItemsSoldByStatus(@Param("status") OrderStatus status);
}

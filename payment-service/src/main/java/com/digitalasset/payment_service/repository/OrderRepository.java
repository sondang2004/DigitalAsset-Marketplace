package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.Order;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.Projection.OrderStatsProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderRepository extends JpaRepository<Order, UUID> {
    Page<Order> findByUserId(String userId, Pageable pageable);
    Page<Order> findByUserIdAndStatus(String userId, OrderStatus status, Pageable pageable);
    boolean existsByUserIdAndStatusAndItemsProductId(String userId, OrderStatus status, UUID productId);

    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items i LEFT JOIN FETCH i.licenseKey WHERE o.userId = :userId")
    Page<Order> findByUserIdWithLicenses(@Param("userId") String userId, Pageable pageable);

    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items i LEFT JOIN FETCH i.licenseKey WHERE o.userId = :userId AND o.status = :status")
    Page<Order> findByUserIdAndStatusWithLicenses(@Param("userId") String userId, @Param("status") OrderStatus status, Pageable pageable);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status = :status")
    BigDecimal getTotalRevenueByStatus(@Param("status") OrderStatus status);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o " +
            "WHERE o.status = :status AND o.createdAt BETWEEN :startDate AND :endDate")
    BigDecimal getTotalRevenueByStatusAndDateRange(@Param("status") OrderStatus status,
                                                   @Param("startDate") LocalDateTime startDate,
                                                   @Param("endDate") LocalDateTime endDate);

    @Query("""
        SELECT COUNT(DISTINCT oi.order.id)
        FROM OrderItem oi
        WHERE oi.sellerId = :sellerId AND oi.order.status = :status
        """)
    Long countOrdersBySeller(@Param("sellerId") UUID sellerId,
                             @Param("status") OrderStatus status);

    @Query("""
        SELECT COUNT(DISTINCT oi.order.userId)
        FROM OrderItem oi
        WHERE oi.sellerId = :sellerId AND oi.order.status = :status
        """)
    Long countDistinctCustomersBySeller(@Param("sellerId") UUID sellerId,
                                        @Param("status") OrderStatus status);

    @Query("""
       SELECT 
           COUNT(o) as totalOrders,
           COALESCE(SUM(o.totalAmount),0) as totalSpent
       FROM Order o
       WHERE o.userId = :userId AND o.status = 'PAID'
       """)
    OrderStatsProjection getOrderStatsByUserId(@Param("userId") String userId);

    Optional<Order> findFirstByUserIdOrderByCreatedAtDesc(String userId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.status = :status")
    Long countByStatus(@Param("status") OrderStatus status);

    @Query("SELECT CAST(o.createdAt AS date) as date, " +
            "COALESCE(SUM(o.totalAmount), 0) as revenue, " +
            "COUNT(o) as orderCount " +
            "FROM Order o " +
            "WHERE o.status = :status AND o.createdAt BETWEEN :startDate AND :endDate " +
            "GROUP BY CAST(o.createdAt AS date) " +
            "ORDER BY CAST(o.createdAt AS date) ASC")
    List<Object[]> getDailyRevenue(@Param("status") OrderStatus status,
                                   @Param("startDate") LocalDateTime startDate,
                                   @Param("endDate") LocalDateTime endDate);

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.userId = :userId")
    Page<Order> findByUserIdWithItems(@Param("userId") String userId, Pageable pageable);

    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.userId = :userId AND o.status = :status")
    Page<Order> findByUserIdAndStatusWithItems(@Param("userId") String userId, @Param("status") OrderStatus status, Pageable pageable);

    @Query("SELECT o.id FROM Order o WHERE o.userId = :userId")
    Page<UUID> findOrderIdsByUserId(@Param("userId") String userId, Pageable pageable);

    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.id IN :ids")
    List<Order> findAllWithItemsByIds(@Param("ids") List<UUID> ids);

    @Query("SELECT COALESCE(SUM(o.platformFee), 0) FROM Order o WHERE o.status = :status")
    BigDecimal getTotalPlatformFeeByStatus(@Param("status") OrderStatus status);

    @Query("SELECT CAST(o.createdAt AS date) as date, " +
            "COALESCE(SUM(o.platformFee), 0) as revenue, " +
            "COUNT(o) as orderCount " +
            "FROM Order o " +
            "WHERE o.status = :status AND o.createdAt BETWEEN :startDate AND :endDate " +
            "GROUP BY CAST(o.createdAt AS date) " +
            "ORDER BY CAST(o.createdAt AS date) ASC")
    List<Object[]> getDailyPlatformFee(@Param("status") OrderStatus status,
                                       @Param("startDate") LocalDateTime startDate,
                                       @Param("endDate") LocalDateTime endDate);
}

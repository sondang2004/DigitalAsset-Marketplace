package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.SellerStats;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SellerStatsRepository extends JpaRepository<SellerStats, UUID> {
    Optional<SellerStats> findBySellerId(UUID sellerId);

    // Lấy top sellers theo doanh thu
    Page<SellerStats> findAllByOrderByTotalEarningsDesc(Pageable pageable);

    // Lấy top sellers theo số lượng bán
    Page<SellerStats> findAllByOrderByTotalItemsSoldDesc(Pageable pageable);

    // Lấy top sellers theo đánh giá
    Page<SellerStats> findAllByOrderByAverageRatingDesc(Pageable pageable);

    // Lấy top sellers theo số đơn hàng
    Page<SellerStats> findAllByOrderByTotalOrdersDesc(Pageable pageable);

    // Kiểm tra tồn tại
    boolean existsBySellerId(UUID sellerId);

    // Cập nhật doanh thu và số lượng bán
    @Query("UPDATE SellerStats s SET s.totalEarnings = s.totalEarnings + :earnings, " +
            "s.totalItemsSold = s.totalItemsSold + :itemsSold, " +
            "s.totalOrders = s.totalOrders + 1 WHERE s.sellerId = :sellerId")
    void updateEarningsAndSales(@Param("sellerId") UUID sellerId,
                                @Param("earnings") BigDecimal earnings,
                                @Param("itemsSold") Long itemsSold);

    // Cập nhật số lượng khách hàng duy nhất
    @Query("UPDATE SellerStats s SET s.uniqueCustomers = :uniqueCustomers WHERE s.sellerId = :sellerId")
    void updateUniqueCustomers(@Param("sellerId") UUID sellerId,
                               @Param("uniqueCustomers") Long uniqueCustomers);

    @Query("SELECT COUNT(DISTINCT o.userId) FROM Order o " +
            "JOIN OrderItem oi ON oi.order.id = o.id " +
            "WHERE oi.sellerId = :sellerId AND o.status = 'PAID'")
    Long countUniqueCustomersBySeller(@Param("sellerId") UUID sellerId);
}

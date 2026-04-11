package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.SellerActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface SellerActivityLogRepository extends JpaRepository<SellerActivityLog, UUID> {
    Page<SellerActivityLog> findBySellerIdOrderByCreatedAtDesc(UUID sellerId, Pageable pageable);

    Page<SellerActivityLog> findBySellerIdAndTypeOrderByCreatedAtDesc(UUID sellerId, String type, Pageable pageable);

    @Query("SELECT COUNT(a) FROM SellerActivityLog a WHERE a.sellerId = :sellerId AND a.createdAt >= CURRENT_DATE")
    long countTodayActivities(@Param("sellerId") UUID sellerId);
}

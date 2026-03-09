package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.SellerRevenue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SellerRevenueRepository extends JpaRepository<SellerRevenue, UUID> {
    List<SellerRevenue> findBySellerId(UUID sellerId);
    List<SellerRevenue> findByOrderItemOrderId(UUID orderId);
}

package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.License;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface LicenseRepository extends JpaRepository<License, UUID> {
    Optional<License> findByBuyerIdAndProductId(UUID buyerId, UUID productId);
    Optional<License> findByOrderId(UUID orderId);
}

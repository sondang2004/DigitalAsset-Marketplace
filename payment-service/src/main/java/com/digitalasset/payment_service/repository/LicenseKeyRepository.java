package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.LicenseKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LicenseKeyRepository extends JpaRepository<LicenseKey, UUID> {
    List<LicenseKey> findByUserId(String userId);
    List<LicenseKey> findByOrderItemOrderId(UUID orderId);
    boolean existsByKeyString(String keyString);
}

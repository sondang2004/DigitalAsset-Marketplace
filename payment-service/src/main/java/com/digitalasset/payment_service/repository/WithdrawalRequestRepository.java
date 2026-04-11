package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.WithdrawalRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface WithdrawalRequestRepository extends JpaRepository<WithdrawalRequest, UUID> {
    Page<WithdrawalRequest> findBySellerIdOrderByCreatedAtDesc(UUID sellerId, Pageable pageable);

    long countBySellerIdAndStatus(UUID sellerId, String status);
}

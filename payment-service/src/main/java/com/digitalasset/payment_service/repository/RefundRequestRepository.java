package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.RefundRequest;
import com.digitalasset.payment_service.domain.enums.RefundStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface RefundRequestRepository extends JpaRepository<RefundRequest, UUID> {
    List<RefundRequest> findByUserId(String userId);
    Page<RefundRequest> findByStatus(RefundStatus status, Pageable pageable);

    boolean existsByOrderIdAndStatusNot(UUID orderId, RefundStatus status);

}

package com.digitalasset.user_service.repository;

import com.digitalasset.user_service.entity.SellerRequest;
import com.digitalasset.user_service.entity.SellerStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SellerRequestRepository extends JpaRepository<SellerRequest, UUID> {
    Optional<SellerRequest> findByUserIdAndStatus(String userId, SellerStatus status);

    List<SellerRequest> findByStatus(SellerStatus status);
    boolean existsByUserIdAndStatus(String userId, SellerStatus status);
}

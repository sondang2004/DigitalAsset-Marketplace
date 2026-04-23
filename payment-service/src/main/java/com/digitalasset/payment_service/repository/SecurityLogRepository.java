package com.digitalasset.payment_service.repository;

import com.digitalasset.payment_service.domain.entity.SecurityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public interface SecurityLogRepository extends JpaRepository<SecurityLog, UUID> {
    @Query("SELECT COUNT(l) FROM SecurityLog l WHERE l.createdAt >= :startOfDay")
    long countTodayLogs(@Param("startOfDay") LocalDateTime startOfDay);

    @Query("SELECT COUNT(l) FROM SecurityLog l WHERE l.action = 'SUSPICIOUS'")
    long countSuspiciousEvents();

    @Query("SELECT COUNT(l) FROM SecurityLog l WHERE l.status = 'BLOCKED'")
    long countBlockedActions();

    @Query("SELECT COUNT(l) FROM SecurityLog l WHERE l.riskScore > 0.9")
    long countHighRisk();

    Page<SecurityLog> findByUserIdContainingIgnoreCaseOrUserEmailContainingIgnoreCase(String userId, String userEmail, Pageable pageable);
    Page<SecurityLog> findByAction(String action, Pageable pageable);
    Page<SecurityLog> findByRiskScoreBetween(Double min, Double max, Pageable pageable);
    Page<SecurityLog> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to, Pageable pageable);
}

package com.digitalasset.user_service.audit.repository;

import com.digitalasset.user_service.audit.entity.UserAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface UserAuditLogRepository extends JpaRepository<UserAuditLog, UUID> {
    List<UserAuditLog> findByUserIdOrderByCreatedAtDesc(String userId);
}

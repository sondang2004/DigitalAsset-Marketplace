package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.FileScanLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FileScanLogRepository extends JpaRepository<FileScanLog, UUID> {
    List<FileScanLog> findByFileUuidOrderByCreatedAtDesc(UUID fileUuid);
}

package com.digitalasset.download_service.repository;

import com.digitalasset.download_service.entity.DownloadLog;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface DownloadLogRepository extends R2dbcRepository<DownloadLog, UUID> {
}

package com.digitalasset.download_service.repository;

import com.digitalasset.download_service.entity.DownloadLimit;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Repository
public interface DownloadLimitRepository extends R2dbcRepository<DownloadLimit, UUID> {
    Mono<DownloadLimit> findByUserIdAndProductId(UUID userId, UUID productId);
}

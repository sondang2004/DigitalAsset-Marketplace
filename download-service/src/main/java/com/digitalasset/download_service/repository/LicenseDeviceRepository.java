package com.digitalasset.download_service.repository;

import com.digitalasset.download_service.entity.LicenseDevice;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface LicenseDeviceRepository extends R2dbcRepository<LicenseDevice, UUID> {
    Mono<Long> countByLicenseId(UUID licenseId);
    Mono<Boolean> existsByLicenseIdAndDeviceFingerprint(UUID licenseId, String deviceFingerprint);
}

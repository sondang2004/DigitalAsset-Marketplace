package com.digitalasset.download_service.repository;

import com.digitalasset.download_service.entity.RevokedLicense;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface RevokedLicenseRepository extends R2dbcRepository<RevokedLicense, UUID> {
}

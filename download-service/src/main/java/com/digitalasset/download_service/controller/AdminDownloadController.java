package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.entity.RevokedLicense;
import com.digitalasset.download_service.repository.RevokedLicenseRepository;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/downloads/revoke")
public class AdminDownloadController {

    private final RevokedLicenseRepository revokedLicenseRepository;

    public AdminDownloadController(RevokedLicenseRepository revokedLicenseRepository) {
        this.revokedLicenseRepository = revokedLicenseRepository;
    }

    @PostMapping("/{licenseId}")
    public Mono<ApiResponse<Boolean>> revokeAccess(@PathVariable UUID licenseId, @RequestParam String reason) {
        RevokedLicense revokedLicense = RevokedLicense.builder()
                .licenseId(licenseId)
                .reason(reason)
                .revokedAt(LocalDateTime.now())
                .build();

        return revokedLicenseRepository.save(revokedLicense)
                .map(saved -> ApiResponse.<Boolean>builder()
                        .code(200)
                        .message("Access revoked successfully.")
                        .result(true)
                        .build());
    }
}

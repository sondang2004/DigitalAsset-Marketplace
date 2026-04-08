package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.LicenseValidationResponse;
import com.digitalasset.product_service.entity.License;
import com.digitalasset.product_service.entity.LicenseStatus;
import com.digitalasset.product_service.repository.LicenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/internal/licenses")
@RequiredArgsConstructor
public class InternalLicenseController {

    private final LicenseRepository licenseRepository;

    @GetMapping("/validate")
    public ResponseEntity<LicenseValidationResponse> validateLicense(
            @RequestParam("buyerId") UUID buyerId,
            @RequestParam("productId") UUID productId) {

        Optional<License> licenseOpt = licenseRepository.findByBuyerIdAndProductId(buyerId, productId);

        if (licenseOpt.isEmpty()) {
            return ResponseEntity.ok(LicenseValidationResponse.builder()
                    .valid(false)
                    .status("NOT_FOUND")
                    .build());
        }

        License license = licenseOpt.get();
        boolean isValid = license.getStatus() == LicenseStatus.ACTIVE;

        return ResponseEntity.ok(LicenseValidationResponse.builder()
                .valid(isValid)
                .licenseId(license.getId())
                .maxDownloads(license.getMaxDownloads())
                .currentDownloads(license.getDownloadCount())
                .status(license.getStatus().name())
                .build());
    }
}

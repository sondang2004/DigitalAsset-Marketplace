package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.entity.License;
import com.digitalasset.product_service.entity.LicenseStatus;
import com.digitalasset.product_service.repository.LicenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/licenses")
@RequiredArgsConstructor
public class AdminLicenseController {

    private final LicenseRepository licenseRepository;

    @PostMapping("/{licenseId}/revoke")
    public ResponseEntity<Map<String, String>> revokeLicense(@PathVariable("licenseId") UUID licenseId) {
        
        License license = licenseRepository.findById(licenseId)
                .orElseThrow(() -> new RuntimeException("License not found"));
        
        license.setStatus(LicenseStatus.REVOKED);
        licenseRepository.save(license);
        
        return ResponseEntity.ok(Map.of(
            "status", license.getStatus().name(),
            "reason", "ADMIN_REVOKED"
        ));
    }
}

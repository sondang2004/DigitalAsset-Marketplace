//package com.digitalasset.download_service.controller;
//
//import com.digitalasset.download_service.dto.response.ApiResponse;
//import com.digitalasset.download_service.service.LicenseService;
//import org.springframework.web.bind.annotation.GetMapping;
//import org.springframework.web.bind.annotation.PathVariable;
//import org.springframework.web.bind.annotation.RequestMapping;
//import org.springframework.web.bind.annotation.RestController;
//import reactor.core.publisher.Mono;
//
//import java.util.UUID;
//
//@RestController
//@RequestMapping("/api/v1/downloads/{productId}/license")
//public class LicenseController {
//
//    private final LicenseService licenseService;
//
//    public LicenseController(LicenseService licenseService) {
//        this.licenseService = licenseService;
//    }
//
//    @GetMapping
//    public Mono<ApiResponse<String>> viewLicenseKey(@PathVariable UUID productId) {
//        // Simulated authenticated user extraction
//        UUID userId = UUID.fromString("00000000-0000-0000-0000-000000000001");
//
//        return licenseService.getLicenseKey(userId, productId)
//                .map(key -> ApiResponse.<String>builder()
//                        .code(200)
//                        .message("License retrieved successfully")
//                        .result(key)
//                        .build());
//    }
//}

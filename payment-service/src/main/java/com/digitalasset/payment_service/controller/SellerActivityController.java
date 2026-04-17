package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.SellerActivityResponse;
import com.digitalasset.payment_service.service.SellerActivityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/seller")
@RequiredArgsConstructor
public class SellerActivityController {
    private final SellerActivityService sellerActivityService;

    @GetMapping("/activity")
    public ResponseEntity<ApiResponse<Page<SellerActivityResponse>>> getSellerActivity(
            @RequestParam UUID sellerId,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal Jwt jwt) {
        
        if (!sellerId.toString().equals(jwt.getSubject())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("You do not have permission to access activity for this seller"));
        }

        try {
            Page<SellerActivityResponse> activity = sellerActivityService.getSellerActivity(sellerId, pageable);
            return ResponseEntity.ok(ApiResponse.success(activity));
        } catch (Exception e) {
            log.error("Error getting seller activity", e);
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}

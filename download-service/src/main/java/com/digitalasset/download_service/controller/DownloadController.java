package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.service.DownloadService;
import com.digitalasset.download_service.utils.DeviceFingerprintGenerator;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/downloads")
public class DownloadController {

    private final DownloadService downloadService;
    private final DeviceFingerprintGenerator fingerprintGenerator;

    public DownloadController(DownloadService downloadService, DeviceFingerprintGenerator fingerprintGenerator) {
        this.downloadService = downloadService;
        this.fingerprintGenerator = fingerprintGenerator;
    }

    @PostMapping("/{productId}")
    public ResponseEntity<Flux<DataBuffer>> downloadProduct(
            @PathVariable UUID productId,
            @RequestHeader(value = HttpHeaders.USER_AGENT, defaultValue = "Unknown") String userAgent,
            @RequestHeader(value = "X-OS", defaultValue = "Unknown") String os,
            @RequestHeader(value = "X-Resolution", defaultValue = "Unknown") String resolution,
            @RequestHeader(value = "X-Forwarded-For", defaultValue = "127.0.0.1") String ipAddress,
            @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader) {

        // Abstracted identity logic - assuming JWT populated 'userId' locally. Setting
        // mock here.
        UUID userId = UUID.fromString("00000000-0000-0000-0000-000000000001"); // Mock mapping

        String deviceFingerprint = fingerprintGenerator.generateFingerprint(userAgent, os, resolution, ipAddress);

        long offset = 0;
        long length = 0;

        // Very basic Range parsing logic
        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            String[] ranges = rangeHeader.substring(6).split("-");
            try {
                offset = Long.parseLong(ranges[0]);
                if (ranges.length > 1 && !ranges[1].isEmpty()) {
                    length = Long.parseLong(ranges[1]) - offset + 1;
                }
            } catch (NumberFormatException ignored) {
            }
        }

        Flux<DataBuffer> streamFlux = downloadService
                .initiateDownload(userId, productId, ipAddress, deviceFingerprint, offset, length);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"product_" + productId + ".zip\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(streamFlux);
    }
}

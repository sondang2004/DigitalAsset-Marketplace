package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.service.DownloadService;
import com.digitalasset.download_service.utils.DeviceFingerprintGenerator;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;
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

    @PostMapping("/{productId}/request")
    public Mono<ResponseEntity<Map<String, String>>> requestDownloadToken(
            @PathVariable UUID productId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.USER_AGENT, defaultValue = "Unknown") String userAgent,
            @RequestHeader(value = "X-OS", defaultValue = "Unknown") String os,
            @RequestHeader(value = "X-Resolution", defaultValue = "Unknown") String resolution,
            @RequestHeader(value = "X-Forwarded-For", defaultValue = "127.0.0.1") String ipAddress) {

        UUID userId = UUID.fromString(jwt.getSubject());
        String token = jwt.getTokenValue();
        String deviceFingerprint = fingerprintGenerator.generateFingerprint(userAgent, os, resolution, ipAddress);

        return downloadService.requestDownloadToken(userId, productId, ipAddress, deviceFingerprint, token)
                .map(t -> ResponseEntity.ok(Map.of("token", t)))
                .onErrorResume(e -> Mono.just(ResponseEntity.status(403).body(Map.of("error", e.getMessage()))));
    }

    @GetMapping("/stream")
    public Mono<ResponseEntity<Flux<DataBuffer>>> streamProduct(
            @RequestParam("token") String token,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.USER_AGENT, defaultValue = "Unknown") String userAgent,
            @RequestHeader(value = "X-OS", defaultValue = "Unknown") String os,
            @RequestHeader(value = "X-Resolution", defaultValue = "Unknown") String resolution,
            @RequestHeader(value = "X-Forwarded-For", defaultValue = "127.0.0.1") String ipAddress,
            @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader) {

        UUID userId = UUID.fromString(jwt.getSubject());
        String deviceFingerprint = fingerprintGenerator.generateFingerprint(userAgent, os, resolution, ipAddress);
        String userEmail = jwt.getClaim("email");
        String jwtToken = jwt.getTokenValue();

        long offset = 0;
        long length = 0;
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

        Flux<DataBuffer> streamFlux = downloadService.streamDownload(
                token, userId, ipAddress, deviceFingerprint, offset, length, userEmail, jwtToken);

        return Mono.just(ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"secure-download.zip\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(streamFlux));
    }
}
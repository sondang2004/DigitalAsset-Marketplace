package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.service.DownloadService;
import com.digitalasset.download_service.utils.DeviceFingerprintGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/downloads")
public class DownloadController {

    private static final Logger log = LoggerFactory.getLogger(DownloadController.class);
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
            @RequestHeader(value = "X-Forwarded-For", required = false) String xForwardedFor,
            @RequestHeader(value = "X-Real-IP", required = false) String xRealIp,
            ServerWebExchange exchange) {

        String ipAddress = getRealIp(xForwardedFor, xRealIp, exchange);
        String deviceFingerprint = fingerprintGenerator.generateFingerprint(userAgent, os, resolution, ipAddress);
        UUID userId = UUID.fromString(jwt.getSubject());
        String token = jwt.getTokenValue();

        return downloadService.requestDownloadToken(userId, productId, ipAddress, deviceFingerprint, token)
                .map(t -> ResponseEntity.ok(Map.of("token", t)))
                .onErrorResume(e -> Mono.just(ResponseEntity.status(403).body(Map.of("error", e.getMessage()))));
    }

    private String getRealIp(String xForwardedFor, String xRealIp, ServerWebExchange exchange) {
        String ip = xForwardedFor;
        if (ip == null || ip.isBlank() || "0.0.0.0".equals(ip) || "unknown".equalsIgnoreCase(ip)) {
            ip = xRealIp;
        }
        if (ip == null || ip.isBlank() || "0.0.0.0".equals(ip) || "unknown".equalsIgnoreCase(ip)) {
            if (exchange.getRequest().getRemoteAddress() != null) {
                ip = exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
            }
        }
        return (ip == null || ip.isBlank()) ? "0.0.0.0" : ip;
    }

    @GetMapping("/stream")
    public Mono<ResponseEntity<Flux<DataBuffer>>> streamProduct(
            @RequestParam("token") String token,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.USER_AGENT, defaultValue = "Unknown") String userAgent,
            @RequestHeader(value = "X-OS", defaultValue = "Unknown") String os,
            @RequestHeader(value = "X-Resolution", defaultValue = "Unknown") String resolution,
            @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader,
            @RequestHeader(value = "X-Forwarded-For", required = false) String xForwardedFor,
            @RequestHeader(value = "X-Real-IP", required = false) String xRealIp,
            ServerWebExchange exchange) {

        String ipAddress = getRealIp(xForwardedFor, xRealIp, exchange);
        if (ipAddress == null || ipAddress.isBlank() || "0.0.0.0".equals(ipAddress) || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = xRealIp;
        }
        if (ipAddress == null || ipAddress.isBlank() || "0.0.0.0".equals(ipAddress) || "unknown".equalsIgnoreCase(ipAddress)) {
            if (exchange.getRequest().getRemoteAddress() != null) {
                ipAddress = exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
            }
        }
        if (ipAddress == null || ipAddress.isBlank()) {
            ipAddress = "0.0.0.0";
        }

        UUID userId = UUID.fromString(jwt.getSubject());
        String deviceFingerprint = fingerprintGenerator.generateFingerprint(userAgent, os, resolution, ipAddress);
        String userEmail = jwt.getClaim("email");
        String jwtToken = jwt.getTokenValue();

        log.info("X-Forwarded-For: {}, X-Real-IP: {}, RemoteAddr: {}", xForwardedFor, xRealIp, exchange.getRequest().getRemoteAddress());

        long offset = 0;
        long length = 0;
        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            String[] ranges = rangeHeader.substring(6).split("-");
            try {
                offset = Long.parseLong(ranges[0]);
                if (ranges.length > 1 && !ranges[1].isEmpty()) {
                    length = Long.parseLong(ranges[1]) - offset + 1;
                }
            } catch (NumberFormatException ignored) {}
        }

        final String finalToken = token;
        final UUID finalUserId = userId;
        final String finalIpAddress = ipAddress;
        final String finalDeviceFingerprint = deviceFingerprint;
        final long finalOffset = offset;
        final long finalLength = length;
        final String finalUserEmail = userEmail;
        final String finalJwtToken = jwtToken;

        return downloadService.getDownloadMetadata(finalToken, finalUserId, finalIpAddress, finalDeviceFingerprint)
                .flatMap(metadata -> {
                    Flux<DataBuffer> streamFlux = downloadService.streamDownload(
                            finalToken, finalUserId, finalIpAddress, finalDeviceFingerprint,
                            finalOffset, finalLength, finalUserEmail, finalJwtToken);
                    String filename = metadata.filename();
                    String contentDisposition = "attachment; filename=\"" + filename + "\"";
                    return Mono.just(ResponseEntity.ok()
                            .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition)
                            .contentType(MediaType.APPLICATION_OCTET_STREAM)
                            .body(streamFlux));
                })
                .onErrorResume(e -> {
                    log.error("Error during streaming: {}", e.getMessage(), e);
                    return Mono.just(ResponseEntity.status(403).build());
                });
    }

    @PostMapping("/by-file/{fileUuid}/request")
    public Mono<ResponseEntity<Map<String, String>>> requestDownloadTokenForFile(
            @PathVariable UUID fileUuid,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.USER_AGENT, defaultValue = "Unknown") String userAgent,
            @RequestHeader(value = "X-OS", defaultValue = "Unknown") String os,
            @RequestHeader(value = "X-Resolution", defaultValue = "Unknown") String resolution,
            @RequestHeader(value = "X-Forwarded-For", required = false) String xForwardedFor,
            @RequestHeader(value = "X-Real-IP", required = false) String xRealIp,
            ServerWebExchange exchange) {

        String ipAddress = getRealIp(xForwardedFor, xRealIp, exchange);
        UUID userId = UUID.fromString(jwt.getSubject());
        String token = jwt.getTokenValue();
        String deviceFingerprint = fingerprintGenerator.generateFingerprint(userAgent, os, resolution, ipAddress);
        return downloadService.requestDownloadTokenForFile(fileUuid, userId, ipAddress, deviceFingerprint, token)
                .map(t -> ResponseEntity.ok(Map.of("token", t)))
                .onErrorResume(e -> Mono.just(ResponseEntity.status(403).body(Map.of("error", e.getMessage()))));
    }

    @GetMapping("/stream-file")
    public Mono<ResponseEntity<Flux<DataBuffer>>> streamFile(
            @RequestParam("token") String token,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.USER_AGENT, defaultValue = "Unknown") String userAgent,
            @RequestHeader(value = "X-OS", defaultValue = "Unknown") String os,
            @RequestHeader(value = "X-Resolution", defaultValue = "Unknown") String resolution,
            @RequestHeader(value = "X-Forwarded-For", required = false) String xForwardedFor,
            @RequestHeader(value = "X-Real-IP", required = false) String xRealIp,
            @RequestHeader(value = HttpHeaders.RANGE, required = false) String rangeHeader,
            ServerWebExchange exchange) {

        String ipAddress = getRealIp(xForwardedFor, xRealIp, exchange);
        UUID userId = UUID.fromString(jwt.getSubject());
        String deviceFingerprint = fingerprintGenerator.generateFingerprint(userAgent, os, resolution, ipAddress);
        long offset = 0, length = 0;
        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            String[] ranges = rangeHeader.substring(6).split("-");
            offset = Long.parseLong(ranges[0]);
            if (ranges.length > 1 && !ranges[1].isEmpty())
                length = Long.parseLong(ranges[1]) - offset + 1;
        }
        String userEmail = jwt.getClaim("email");
        String jwtToken = jwt.getTokenValue();

        // Tạo các biến final
        final String finalToken = token;
        final UUID finalUserId = userId;
        final String finalIpAddress = ipAddress;
        final String finalDeviceFingerprint = deviceFingerprint;
        final long finalOffset = offset;
        final long finalLength = length;
        final String finalUserEmail = userEmail;
        final String finalJwtToken = jwtToken;

        return downloadService.getFileMetadata(finalToken, finalUserId, finalIpAddress, finalDeviceFingerprint)
                .flatMap(meta -> {
                    Flux<DataBuffer> streamFlux = downloadService.streamFile(
                            finalToken, finalUserId, finalIpAddress, finalDeviceFingerprint,
                            finalOffset, finalLength, finalUserEmail, finalJwtToken);
                    String filename = meta.getOriginalFilename();
                    String contentDisposition = "attachment; filename=\"" + filename + "\"";
                    return Mono.just(ResponseEntity.ok()
                            .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition)
                            .contentType(MediaType.APPLICATION_OCTET_STREAM)
                            .body(streamFlux));
                })
                .onErrorResume(e -> {
                    log.error("Error during file streaming: {}", e.getMessage(), e);
                    return Mono.just(ResponseEntity.status(403).build());
                });
    }
}
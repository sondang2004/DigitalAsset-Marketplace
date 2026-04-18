package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.exception.GlobalExceptionHandler;
import com.digitalasset.download_service.service.DownloadService;
import com.digitalasset.download_service.utils.DeviceFingerprintGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class DownloadControllerTest {

    private WebTestClient webTestClient;

    @Mock
    private DownloadService downloadService;

    @Mock
    private DeviceFingerprintGenerator fingerprintGenerator;

    @Mock
    private Jwt jwt;   // ← thêm mock Jwt

    @InjectMocks
    private DownloadController downloadController;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToController(downloadController)
                .controllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void testRequestDownloadTokenSuccess() {
        UUID productId = UUID.randomUUID();
        String mockTokenValue = "mock-jwt-token";
        String expectedDownloadToken = "download-token-123";

        // Mock Jwt
        when(jwt.getSubject()).thenReturn("123e4567-e89b-12d3-a456-426614174000");
        when(jwt.getTokenValue()).thenReturn(mockTokenValue);

        when(fingerprintGenerator.generateFingerprint(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("mock-fingerprint");

        // Mock service với 5 tham số (bao gồm token)
        when(downloadService.requestDownloadToken(
                any(UUID.class), any(UUID.class), anyString(), anyString(), anyString()))
                .thenReturn(Mono.just(expectedDownloadToken));

        webTestClient.post()
                .uri("/api/v1/downloads/{productId}/request", productId)
                .header("User-Agent", "Mozilla/5.0")
                .header("X-OS", "Windows")
                .header("X-Resolution", "1920x1080")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.token").isEqualTo(expectedDownloadToken);
    }

    @Test
    void testRequestDownloadTokenForbidden() {
        UUID productId = UUID.randomUUID();
        String mockTokenValue = "mock-jwt-token";

        when(jwt.getSubject()).thenReturn("123e4567-e89b-12d3-a456-426614174000");
        when(jwt.getTokenValue()).thenReturn(mockTokenValue);
        when(fingerprintGenerator.generateFingerprint(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("mock-fingerprint");

        when(downloadService.requestDownloadToken(
                any(UUID.class), any(UUID.class), anyString(), anyString(), anyString()))
                .thenReturn(Mono.error(new RuntimeException("Access Denied")));

        webTestClient.post()
                .uri("/api/v1/downloads/{productId}/request", productId)
                .header("User-Agent", "Mozilla/5.0")
                .header("X-OS", "Windows")
                .header("X-Resolution", "1920x1080")
                .exchange()
                .expectStatus().isForbidden();
    }
}
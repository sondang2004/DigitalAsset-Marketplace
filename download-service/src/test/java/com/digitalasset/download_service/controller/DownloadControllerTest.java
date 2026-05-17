package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.service.DownloadService;
import com.digitalasset.download_service.utils.DeviceFingerprintGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class DownloadControllerTest {

    @Mock
    private DownloadService downloadService;

    @Mock
    private DeviceFingerprintGenerator fingerprintGenerator;

    @Mock
    private Jwt jwt;   // ← thêm mock Jwt

    @InjectMocks
    private DownloadController downloadController;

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

        ResponseEntity<Map<String, String>> response = downloadController.requestDownloadToken(
                productId,
                jwt,
                "Mozilla/5.0",
                "Windows",
                "1920x1080",
                "203.0.113.10",
                null,
                exchange())
                .block();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("token", expectedDownloadToken);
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

        ResponseEntity<Map<String, String>> response = downloadController.requestDownloadToken(
                productId,
                jwt,
                "Mozilla/5.0",
                "Windows",
                "1920x1080",
                null,
                "198.51.100.20",
                exchange())
                .block();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).containsEntry("error", "Access Denied");
    }

    @Test
    void streamProduct_ShouldReturnStreamWithFilenameAndParseRange() {
        UUID userId = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        UUID productId = UUID.randomUUID();
        when(jwt.getSubject()).thenReturn(userId.toString());
        when(jwt.getTokenValue()).thenReturn("jwt-token");
        when(jwt.getClaim("email")).thenReturn("user@example.com");
        when(fingerprintGenerator.generateFingerprint(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("device");
        when(downloadService.getDownloadMetadata("download-token", userId, "198.51.100.1", "device"))
                .thenReturn(Mono.just(new DownloadService.DownloadMetadata(productId, "asset.pdf", "application/pdf")));
        when(downloadService.streamDownload(eq("download-token"), eq(userId), eq("198.51.100.1"), eq("device"),
                eq(10L), eq(10L), eq("user@example.com"), eq("jwt-token")))
                .thenReturn(Flux.just(new DefaultDataBufferFactory().wrap("bytes".getBytes())));

        ResponseEntity<Flux<DataBuffer>> response = downloadController.streamProduct(
                "download-token",
                jwt,
                "UA",
                "Windows",
                "1920x1080",
                "bytes=10-19",
                "unknown",
                "198.51.100.1",
                exchange())
                .block();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("asset.pdf");
    }

    @Test
    void streamProduct_ShouldReturnForbiddenWhenMetadataFailsAndIgnoreBadRange() {
        UUID userId = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        when(jwt.getSubject()).thenReturn(userId.toString());
        when(jwt.getTokenValue()).thenReturn("jwt-token");
        when(jwt.getClaim("email")).thenReturn("user@example.com");
        when(fingerprintGenerator.generateFingerprint(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("device");
        when(downloadService.getDownloadMetadata("bad", userId, "203.0.113.10", "device"))
                .thenReturn(Mono.error(new RuntimeException("denied")));

        ResponseEntity<Flux<DataBuffer>> response = downloadController.streamProduct(
                "bad",
                jwt,
                "UA",
                "Windows",
                "1920x1080",
                "bytes=abc-def",
                "203.0.113.10",
                null,
                exchange())
                .block();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void byFileEndpoints_ShouldRequestTokenAndStreamFile() {
        UUID userId = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        UUID fileUuid = UUID.randomUUID();
        when(jwt.getSubject()).thenReturn(userId.toString());
        when(jwt.getTokenValue()).thenReturn("jwt-token");
        when(jwt.getClaim("email")).thenReturn("user@example.com");
        when(fingerprintGenerator.generateFingerprint(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("device");
        when(downloadService.requestDownloadTokenForFile(fileUuid, userId, "203.0.113.5", "device", "jwt-token"))
                .thenReturn(Mono.just("file-token"));

        ResponseEntity<Map<String, String>> tokenResponse = downloadController.requestDownloadTokenForFile(
                fileUuid, jwt, "UA", "Windows", "1920x1080", "203.0.113.5", null, exchange()).block();

        assertThat(tokenResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(tokenResponse.getBody()).containsEntry("token", "file-token");

        when(downloadService.getFileMetadata("file-token", userId, "203.0.113.5", "device"))
                .thenReturn(Mono.just(com.digitalasset.download_service.dto.response.InternalProductStorageDto.builder()
                        .originalFilename("asset.zip")
                        .build()));
        when(downloadService.streamFile(eq("file-token"), eq(userId), eq("203.0.113.5"), eq("device"),
                eq(0L), eq(0L), eq("user@example.com"), eq("jwt-token")))
                .thenReturn(Flux.just(new DefaultDataBufferFactory().wrap("zip".getBytes())));

        ResponseEntity<Flux<DataBuffer>> streamResponse = downloadController.streamFile(
                "file-token", jwt, "UA", "Windows", "1920x1080", "203.0.113.5", null, null, exchange()).block();

        assertThat(streamResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(streamResponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("asset.zip");
    }

    private MockServerWebExchange exchange() {
        return MockServerWebExchange.from(MockServerHttpRequest.post("/api/v1/downloads/test/request")
                .header(HttpHeaders.HOST, "localhost")
                .remoteAddress(new java.net.InetSocketAddress("127.0.0.1", 8080)));
    }
}

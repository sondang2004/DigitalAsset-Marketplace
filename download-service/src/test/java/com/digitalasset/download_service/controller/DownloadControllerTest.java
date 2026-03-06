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
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class DownloadControllerTest {

        private WebTestClient webTestClient;

        @Mock
        private DownloadService downloadService;

        @Mock
        private DeviceFingerprintGenerator fingerprintGenerator;

        @InjectMocks
        private DownloadController downloadController;

        @BeforeEach
        void setUp() {
                webTestClient = WebTestClient.bindToController(downloadController)
                                .controllerAdvice(new GlobalExceptionHandler())
                                .build();
        }

        @Test
        void testDownloadProductSuccess() {
                UUID productId = UUID.randomUUID();

                when(fingerprintGenerator.generateFingerprint(anyString(), anyString(), anyString(), anyString()))
                                .thenReturn("mock-fingerprint");

                DataBuffer mockBuffer = new DefaultDataBufferFactory()
                                .wrap("mock-file-data".getBytes(StandardCharsets.UTF_8));

                when(downloadService.initiateDownload(any(UUID.class), any(UUID.class), anyString(), anyString(),
                                anyLong(), anyLong()))
                                .thenReturn(Flux.just(mockBuffer));

                webTestClient.post()
                                .uri("/api/v1/downloads/{productId}", productId)
                                .exchange()
                                .expectStatus().isOk()
                                .expectHeader().contentType("application/octet-stream")
                                .expectBody(String.class).isEqualTo("mock-file-data");
        }

        @Test
        void testDownloadProductForbidden() {
                UUID productId = UUID.randomUUID();

                when(fingerprintGenerator.generateFingerprint(anyString(), anyString(), anyString(), anyString()))
                                .thenReturn("mock-fingerprint");

                when(downloadService.initiateDownload(any(UUID.class), any(UUID.class), anyString(), anyString(),
                                anyLong(), anyLong()))
                                .thenReturn(Flux.error(new RuntimeException("Access Denied")));

                webTestClient.post()
                                .uri("/api/v1/downloads/{productId}", productId)
                                .exchange()
                                .expectStatus().isForbidden()
                                .expectBody()
                                .jsonPath("$.code").isEqualTo(403)
                                .jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Access Denied"));
        }
}

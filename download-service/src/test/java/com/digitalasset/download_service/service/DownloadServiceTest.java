package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.client.UserServiceClient;
import com.digitalasset.download_service.drm.FingerprintService;
import com.digitalasset.download_service.drm.WatermarkEngine;
import com.digitalasset.download_service.dto.response.InternalProductStorageDto;
import com.digitalasset.download_service.utils.AES256EncryptionUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.buffer.DataBuffer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DownloadServiceTest {

    @Mock private LicenseService licenseService;
    @Mock private FraudDetectionService fraudDetectionService;
    @Mock private StorageService storageService;
    @Mock private ProductServiceClient productServiceClient;
    @Mock private AES256EncryptionUtil aes256EncryptionUtil;
    @Mock private FingerprintService fingerprintService;
    @Mock private WatermarkEngine watermarkEngine;
    @Mock private TokenService tokenService;
    @Mock private KmsService kmsService;
    @Mock private PaymentServiceClient paymentServiceClient;
    @Mock private LogService logService;
    @Mock private UserServiceClient userServiceClient;

    @Test
    void requestDownloadToken_ShouldIssueTokenAndPropagateFailures() {
        DownloadService service = service();
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        when(licenseService.validateLicense(userId, productId, "jwt", "device")).thenReturn(Mono.just(true));
        when(fraudDetectionService.evaluateRisk(userId, "1.1.1.1", "device", "jwt")).thenReturn(Mono.just(0.1));
        when(tokenService.generateToken(userId, productId, "1.1.1.1", "device", 3600)).thenReturn("download-token");

        StepVerifier.create(service.requestDownloadToken(userId, productId, "1.1.1.1", "device", "jwt"))
                .expectNext("download-token")
                .verifyComplete();

        when(licenseService.validateLicense(userId, productId, "jwt", "device")).thenReturn(Mono.just(false));
        StepVerifier.create(service.requestDownloadToken(userId, productId, "1.1.1.1", "device", "jwt"))
                .expectErrorMessage("Access Denied: ...")
                .verify();

        when(licenseService.validateLicense(userId, productId, "jwt", "device")).thenReturn(Mono.just(true));
        when(fraudDetectionService.evaluateRisk(userId, "1.1.1.1", "device", "jwt")).thenReturn(Mono.just(0.8));
        StepVerifier.create(service.requestDownloadToken(userId, productId, "1.1.1.1", "device", "jwt"))
                .expectErrorMessage("Download Blocked: Unusual activity detected.")
                .verify();
    }

    @Test
    void requestDownloadTokenForFile_ShouldLoadFileInfoAndIssueToken() {
        DownloadService service = service();
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID fileUuid = UUID.randomUUID();
        when(productServiceClient.getFileInfo(fileUuid)).thenReturn(InternalProductStorageDto.builder().productId(productId).build());
        when(licenseService.validateLicense(userId, productId, "jwt", "device")).thenReturn(Mono.just(true));
        when(fraudDetectionService.evaluateRisk(userId, "1.1.1.1", "device", "jwt")).thenReturn(Mono.just(0.1));
        when(tokenService.generateTokenForFile(fileUuid, userId, "1.1.1.1", "device", 3600)).thenReturn("file-token");

        StepVerifier.create(service.requestDownloadTokenForFile(fileUuid, userId, "1.1.1.1", "device", "jwt"))
                .expectNext("file-token")
                .verifyComplete();
    }

    @Test
    void streamDownload_ShouldValidateTokenProcessStreamAndHashOutput() throws Exception {
        DownloadService service = service();
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        InternalProductStorageDto meta = InternalProductStorageDto.builder()
                .productId(productId)
                .storageBucket("assets")
                .objectKey("folder/file.txt")
                .fileHash("source-hash")
                .contentType("")
                .fileSize(100L)
                .build();
        when(tokenService.validateToken("token", userId, "1.1.1.1", "device")).thenReturn(productId);
        when(productServiceClient.getProductStorageMetadata(productId)).thenReturn(meta);
        when(storageService.fetchFileStream("assets", "folder/file.txt", 0, 0))
                .thenReturn(Mono.just(new ByteArrayInputStream("file-content".getBytes(StandardCharsets.UTF_8))));
        when(fingerprintService.generatePayload(eq(userId), eq(productId), anyString(), eq("device"), eq("source-hash")))
                .thenReturn("fingerprint");
        when(watermarkEngine.applyWatermark(any(), eq("application/octet-stream"), eq("fingerprint"), eq(100L)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Flux<DataBuffer> result = service.streamDownload("token", userId, "1.1.1.1", "device", 0, 0, "u@example.com", "jwt");

        StepVerifier.create(result.map(buffer -> {
                    byte[] bytes = new byte[buffer.readableByteCount()];
                    buffer.read(bytes);
                    return new String(bytes, StandardCharsets.UTF_8);
                }))
                .expectNext("file-content")
                .verifyComplete();
    }

    @Test
    void streamDownload_ShouldReturnErrorWhenTokenInvalid() {
        DownloadService service = service();
        UUID userId = UUID.randomUUID();
        when(tokenService.validateToken("bad", userId, "1.1.1.1", "device")).thenThrow(new RuntimeException("bad token"));

        StepVerifier.create(service.streamDownload("bad", userId, "1.1.1.1", "device", 0, 0, "u@example.com", "jwt"))
                .expectErrorMessage("Token Validation Failed: bad token")
                .verify();
    }

    @Test
    void fileMetadataAndDownloadMetadata_ShouldUseTokenAndProductClient() {
        DownloadService service = service();
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID fileUuid = UUID.randomUUID();
        when(tokenService.validateToken("token", userId, "1.1.1.1", "device")).thenReturn(productId);
        when(productServiceClient.getProductStorageMetadata(productId)).thenReturn(InternalProductStorageDto.builder()
                .objectKey("dir/name.pdf")
                .contentType("application/pdf")
                .build());

        StepVerifier.create(service.getDownloadMetadata("token", userId, "1.1.1.1", "device"))
                .assertNext(metadata -> {
                    assertThat(metadata.productId()).isEqualTo(productId);
                    assertThat(metadata.filename()).isEqualTo("name.pdf");
                    assertThat(metadata.contentType()).isEqualTo("application/pdf");
                })
                .verifyComplete();

        when(tokenService.validateTokenForFile("file-token", userId, "1.1.1.1", "device")).thenReturn(fileUuid);
        when(productServiceClient.getFileInfo(fileUuid)).thenReturn(InternalProductStorageDto.builder().originalFilename("asset.zip").build());
        StepVerifier.create(service.getFileMetadata("file-token", userId, "1.1.1.1", "device"))
                .assertNext(meta -> assertThat(meta.getOriginalFilename()).isEqualTo("asset.zip"))
                .verifyComplete();
    }

    private DownloadService service() {
        return new DownloadService(
                licenseService,
                fraudDetectionService,
                storageService,
                productServiceClient,
                aes256EncryptionUtil,
                fingerprintService,
                watermarkEngine,
                tokenService,
                kmsService,
                paymentServiceClient,
                new ObjectMapper(),
                logService,
                userServiceClient);
    }
}

package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.client.UserServiceClient;
import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.dto.response.InternalProductStorageDto;
import com.digitalasset.download_service.dto.response.ProductResponse;
import com.digitalasset.download_service.dto.response.UserInfoResponse;
import com.digitalasset.download_service.drm.FingerprintService;
import com.digitalasset.download_service.drm.WatermarkEngine;
import com.digitalasset.download_service.utils.AES256EncryptionUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.buffer.DataBuffer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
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

    @InjectMocks
    private DownloadService downloadService;

    @Test
    void requestDownloadToken_ShouldIssueTokenAndPropagateFailures() {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String ip = "1.1.1.1";
        String device = "device";
        String token = "jwt-token";

        // Product exists
        ProductResponse productResponse = ProductResponse.builder().id(productId).build();
        ApiResponse<ProductResponse> productApiResponse = ApiResponse.<ProductResponse>builder()
                .code(200).message("OK").result(productResponse).build();
        when(productServiceClient.getProduct(productId)).thenReturn(productApiResponse);

        // User not suspended
        UserInfoResponse userInfo = UserInfoResponse.builder().status("ACTIVE").build();
        ApiResponse<UserInfoResponse> userApiResponse = ApiResponse.<UserInfoResponse>builder()
                .code(200).message("OK").result(userInfo).build();
        when(userServiceClient.getUserInfo(userId)).thenReturn(userApiResponse);

        // Happy path
        when(licenseService.validateLicense(eq(userId), eq(productId), eq(token), eq(device)))
                .thenReturn(Mono.just(true));
        when(fraudDetectionService.evaluateRisk(eq(userId), eq(ip), eq(device), eq(token)))
                .thenReturn(Mono.just(0.1));
        // Sửa: anyLong() thay vì anyInt()
        when(tokenService.generateToken(eq(userId), eq(productId), eq(ip), eq(device), anyLong()))
                .thenReturn("download-token");

        StepVerifier.create(downloadService.requestDownloadToken(userId, productId, ip, device, token))
                .expectNext("download-token")
                .verifyComplete();

        // License invalid
        when(licenseService.validateLicense(eq(userId), eq(productId), eq(token), eq(device)))
                .thenReturn(Mono.just(false));
        StepVerifier.create(downloadService.requestDownloadToken(userId, productId, ip, device, token))
                .expectErrorMatches(e -> e.getMessage().contains("Access Denied"))
                .verify();

        // Risk > 0.7
        when(licenseService.validateLicense(eq(userId), eq(productId), eq(token), eq(device)))
                .thenReturn(Mono.just(true));
        when(fraudDetectionService.evaluateRisk(eq(userId), eq(ip), eq(device), eq(token)))
                .thenReturn(Mono.just(0.8));
        StepVerifier.create(downloadService.requestDownloadToken(userId, productId, ip, device, token))
                .expectErrorMatches(e -> e.getMessage().contains("Unusual activity detected"))
                .verify();
    }

    @Test
    void requestDownloadTokenForFile_ShouldLoadFileInfoAndIssueToken() {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID fileUuid = UUID.randomUUID();
        String ip = "1.1.1.1";
        String device = "device";
        String token = "jwt-token";

        InternalProductStorageDto fileInfo = InternalProductStorageDto.builder()
                .productId(productId).build();
        when(productServiceClient.getFileInfo(fileUuid)).thenReturn(fileInfo);

        // Product exists
        ProductResponse productResponse = ProductResponse.builder().id(productId).build();
        ApiResponse<ProductResponse> productApiResponse = ApiResponse.<ProductResponse>builder()
                .code(200).message("OK").result(productResponse).build();
        when(productServiceClient.getProduct(productId)).thenReturn(productApiResponse);

        // User not suspended
        UserInfoResponse userInfo = UserInfoResponse.builder().status("ACTIVE").build();
        ApiResponse<UserInfoResponse> userApiResponse = ApiResponse.<UserInfoResponse>builder()
                .code(200).message("OK").result(userInfo).build();
        when(userServiceClient.getUserInfo(userId)).thenReturn(userApiResponse);

        when(licenseService.validateLicense(eq(userId), eq(productId), eq(token), eq(device)))
                .thenReturn(Mono.just(true));
        when(fraudDetectionService.evaluateRisk(eq(userId), eq(ip), eq(device), eq(token)))
                .thenReturn(Mono.just(0.1));
        when(tokenService.generateTokenForFile(eq(fileUuid), eq(userId), eq(ip), eq(device), anyLong()))
                .thenReturn("file-token");

        StepVerifier.create(downloadService.requestDownloadTokenForFile(fileUuid, userId, ip, device, token))
                .expectNext("file-token")
                .verifyComplete();
    }

    @Test
    void streamDownload_ShouldValidateTokenProcessStreamAndHashOutput() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String tokenValue = "valid-token";
        String ip = "1.1.1.1";
        String device = "device";
        long offset = 0;
        long length = 0;
        String userEmail = "user@example.com";
        String jwtToken = "jwt";

        when(tokenService.validateToken(tokenValue, userId, ip, device)).thenReturn(productId);

        InternalProductStorageDto meta = InternalProductStorageDto.builder()
                .productId(productId)
                .storageBucket("assets")
                .objectKey("folder/file.txt")
                .fileHash("source-hash")
                .contentType("application/octet-stream")
                .fileSize(100L)
                // Không set encryptedAssetKey -> không gọi decrypt
                .build();
        when(productServiceClient.getProductStorageMetadata(productId)).thenReturn(meta);

        InputStream fakeStream = new ByteArrayInputStream("file-content".getBytes(StandardCharsets.UTF_8));
        when(storageService.fetchFileStream("assets", "folder/file.txt", offset, length))
                .thenReturn(Mono.just(fakeStream));

        // Bỏ stub decrypt vì không dùng đến
        // when(aes256EncryptionUtil.decryptStreamWithKey(any(), any())).thenReturn(fakeStream);

        when(fingerprintService.generatePayload(eq(userId), eq(productId), anyString(), eq(device), eq("source-hash")))
                .thenReturn("fingerprint");
        when(watermarkEngine.applyWatermark(any(), anyString(), eq("fingerprint"), eq(100L)))
                .thenAnswer(inv -> inv.getArgument(0));

        Flux<DataBuffer> result = downloadService.streamDownload(tokenValue, userId, ip, device, offset, length, userEmail, jwtToken);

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
        UUID userId = UUID.randomUUID();
        String ip = "1.1.1.1";
        String device = "device";
        when(tokenService.validateToken("bad", userId, ip, device))
                .thenThrow(new RuntimeException("bad token"));

        StepVerifier.create(downloadService.streamDownload("bad", userId, ip, device, 0, 0, "email", "jwt"))
                .expectErrorMessage("Token Validation Failed: bad token")
                .verify();
    }

    @Test
    void fileMetadataAndDownloadMetadata_ShouldUseTokenAndProductClient() {
        UUID userId = UUID.randomUUID();
        String token = "token";
        String ip = "1.1.1.1";
        String device = "device";
        UUID productId = UUID.randomUUID();
        when(tokenService.validateToken(token, userId, ip, device)).thenReturn(productId);
        InternalProductStorageDto meta = InternalProductStorageDto.builder()
                .objectKey("dir/name.pdf")
                .contentType("application/pdf")
                .build();
        when(productServiceClient.getProductStorageMetadata(productId)).thenReturn(meta);

        StepVerifier.create(downloadService.getDownloadMetadata(token, userId, ip, device))
                .assertNext(metadata -> {
                    assertThat(metadata.productId()).isEqualTo(productId);
                    assertThat(metadata.filename()).isEqualTo("name.pdf");
                    assertThat(metadata.contentType()).isEqualTo("application/pdf");
                })
                .verifyComplete();

        UUID fileUuid = UUID.randomUUID();
        when(tokenService.validateTokenForFile("file-token", userId, ip, device)).thenReturn(fileUuid);
        InternalProductStorageDto fileMeta = InternalProductStorageDto.builder()
                .originalFilename("asset.zip")
                .build();
        when(productServiceClient.getFileInfo(fileUuid)).thenReturn(fileMeta);

        StepVerifier.create(downloadService.getFileMetadata("file-token", userId, ip, device))
                .assertNext(meta2 -> assertThat(meta2.getOriginalFilename()).isEqualTo("asset.zip"))
                .verifyComplete();
    }
}
package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.entity.DownloadLimit;
import com.digitalasset.download_service.entity.LicenseDevice;
import com.digitalasset.download_service.entity.RevokedLicense;
import com.digitalasset.download_service.repository.DownloadLimitRepository;
import com.digitalasset.download_service.repository.LicenseDeviceRepository;
import com.digitalasset.download_service.repository.RevokedLicenseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenAndLicenseServiceTest {

    @Mock private PaymentServiceClient paymentServiceClient;
    @Mock private DownloadLimitRepository downloadLimitRepository;
    @Mock private RevokedLicenseRepository revokedLicenseRepository;
    @Mock private LicenseDeviceRepository licenseDeviceRepository;

    @Test
    void tokenService_ShouldGenerateValidateAndRejectInvalidTokens() {
        TokenService service = new TokenService();
        ReflectionTestUtils.setField(service, "hmacSecret", "test-secret");
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        String token = service.generateToken(userId, productId, "1.1.1.1", "device", 60);

        assertThat(service.validateToken(token, userId, "1.1.1.1", "device")).isEqualTo(productId);
        StepVerifier.create(service.validateTokenReactive(token, userId, "1.1.1.1", "device"))
                .expectNext(productId)
                .verifyComplete();
        assertThatThrownBy(() -> service.validateToken(token, UUID.randomUUID(), "1.1.1.1", "device"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("does not belong");
        assertThatThrownBy(() -> service.validateToken(token, userId, "2.2.2.2", "device"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("signature");
        assertThatThrownBy(() -> service.validateToken("bad-token", userId, "1.1.1.1", "device"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Malformed");
    }

    @Test
    void tokenService_ShouldHandleFileTokensAndExpiredPayload() {
        TokenService service = new TokenService();
        ReflectionTestUtils.setField(service, "hmacSecret", "test-secret");
        UUID userId = UUID.randomUUID();
        UUID fileUuid = UUID.randomUUID();

        String token = service.generateTokenForFile(fileUuid, userId, "1.1.1.1", "device", 60);

        assertThat(service.validateTokenForFile(token, userId, "1.1.1.1", "device")).isEqualTo(fileUuid);
        assertThatThrownBy(() -> service.validateTokenForFile(token, UUID.randomUUID(), "1.1.1.1", "device"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("does not belong");

        String expiredPayload = userId + ":" + fileUuid + ":" + Instant.now().minusSeconds(10).getEpochSecond();
        String expired = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(expiredPayload.getBytes(StandardCharsets.UTF_8)) + ".bad";
        assertThatThrownBy(() -> service.validateTokenForFile(expired, userId, "1.1.1.1", "device"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void licenseService_ShouldValidateOwnedLicenseAndCreateFirstDeviceAndLimit() {
        LicenseService service = new LicenseService(paymentServiceClient, downloadLimitRepository, revokedLicenseRepository, licenseDeviceRepository);
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        when(paymentServiceClient.checkOwnership(productId, userId.toString(), "Bearer jwt"))
                .thenReturn(true);
        when(revokedLicenseRepository.findById(any(UUID.class))).thenReturn(Mono.empty());
        when(licenseDeviceRepository.existsByLicenseIdAndDeviceFingerprint(any(UUID.class), eq("device"))).thenReturn(Mono.just(false));
        when(licenseDeviceRepository.countByLicenseId(any(UUID.class))).thenReturn(Mono.just(0L));
        when(licenseDeviceRepository.save(any(LicenseDevice.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        when(downloadLimitRepository.findByUserIdAndProductId(userId, productId)).thenReturn(Mono.empty());
        when(downloadLimitRepository.save(any(DownloadLimit.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(service.validateLicense(userId, productId, "jwt", "device"))
                .expectNext(true)
                .verifyComplete();

        ArgumentCaptor<DownloadLimit> limitCaptor = ArgumentCaptor.forClass(DownloadLimit.class);
        verify(downloadLimitRepository).save(limitCaptor.capture());
        assertThat(limitCaptor.getValue().getDownloadCount()).isEqualTo(1);
        verify(licenseDeviceRepository).save(any(LicenseDevice.class));
    }

    @Test
    void licenseService_ShouldRejectOwnershipRevokedDeviceAndDownloadLimit() {
        LicenseService service = new LicenseService(paymentServiceClient, downloadLimitRepository, revokedLicenseRepository, licenseDeviceRepository);
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        // Stub chung
        lenient().when(revokedLicenseRepository.findById(any(UUID.class))).thenReturn(Mono.empty());
        lenient().when(licenseDeviceRepository.existsByLicenseIdAndDeviceFingerprint(any(UUID.class), anyString())).thenReturn(Mono.just(true));

        // Tạo DownloadLimit đã đạt giới hạn (999)
        DownloadLimit limitReached = DownloadLimit.builder()
                .userId(userId)
                .productId(productId)
                .downloadCount(999) // MAX_DOWNLOADS_PER_LICENSE = 999
                .build();
        lenient().when(downloadLimitRepository.findByUserIdAndProductId(any(UUID.class), any(UUID.class)))
                .thenReturn(Mono.just(limitReached));
        lenient().when(downloadLimitRepository.save(any(DownloadLimit.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        // Trường hợp ownership bị thu hồi
        when(paymentServiceClient.checkOwnership(productId, userId.toString(), "Bearer jwt"))
                .thenReturn(false);
        StepVerifier.create(service.validateLicense(userId, productId, "jwt", "device"))
                .expectNext(false)
                .verifyComplete();

        // Trường hợp license bị revoked
        when(paymentServiceClient.checkOwnership(productId, userId.toString(), "Bearer jwt"))
                .thenReturn(true);
        when(revokedLicenseRepository.findById(any(UUID.class))).thenReturn(Mono.just(RevokedLicense.builder().licenseId(UUID.randomUUID()).reason("chargeback").build()));
        StepVerifier.create(service.validateLicense(userId, productId, "jwt", "device"))
                .expectNext(false)
                .verifyComplete();

        // Trường hợp vượt quá số device (MAX_DEVICES_PER_LICENSE = 2)
        when(revokedLicenseRepository.findById(any(UUID.class))).thenReturn(Mono.empty());
        when(licenseDeviceRepository.existsByLicenseIdAndDeviceFingerprint(any(UUID.class), eq("device"))).thenReturn(Mono.just(false));
        when(licenseDeviceRepository.countByLicenseId(any(UUID.class))).thenReturn(Mono.just(2L));
        StepVerifier.create(service.validateLicense(userId, productId, "jwt", "device"))
                .expectNext(false)
                .verifyComplete();

        // Trường hợp vượt quá download limit
        when(licenseDeviceRepository.existsByLicenseIdAndDeviceFingerprint(any(UUID.class), eq("known-device"))).thenReturn(Mono.just(true));
        // Sử dụng limitReached đã có downloadCount = 999
        StepVerifier.create(service.validateLicense(userId, productId, "jwt", "known-device"))
                .expectNext(false)
                .verifyComplete();
    }
}

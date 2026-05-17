package com.digitalasset.download_service.controller;

import com.digitalasset.download_service.client.ProductServiceClient;
import com.digitalasset.download_service.client.UserServiceClient;
import com.digitalasset.download_service.config.JwtAccessDeniedHandler;
import com.digitalasset.download_service.config.JwtAuthenticationEntryPoint;
import com.digitalasset.download_service.config.KeyCloakRoleConverter;
import com.digitalasset.download_service.drm.ForensicExtractionService;
import com.digitalasset.download_service.dto.response.ApiResponse;
import com.digitalasset.download_service.dto.response.ProductResponse;
import com.digitalasset.download_service.dto.response.UserInfoResponse;
import com.digitalasset.download_service.entity.RevokedLicense;
import com.digitalasset.download_service.exception.AppException;
import com.digitalasset.download_service.exception.ErrorCode;
import com.digitalasset.download_service.exception.GlobalExceptionHandler;
import com.digitalasset.download_service.repository.DownloadLogRepository;
import com.digitalasset.download_service.repository.RevokedLicenseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ControllerConfigExceptionTest {

    @Mock private RevokedLicenseRepository revokedLicenseRepository;
    @Mock private DownloadLogRepository downloadLogRepository;
    @Mock private ForensicExtractionService extractionService;
    @Mock private UserServiceClient userServiceClient;
    @Mock private ProductServiceClient productServiceClient;
    @Mock private FilePart filePart;

    @Test
    void adminAndInternalControllers_ShouldDelegateRepositories() {
        AdminDownloadController adminController = new AdminDownloadController(revokedLicenseRepository);
        UUID licenseId = UUID.randomUUID();
        when(revokedLicenseRepository.save(any(RevokedLicense.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        StepVerifier.create(adminController.revokeAccess(licenseId, "chargeback"))
                .assertNext(response -> {
                    assertThat(response.getCode()).isEqualTo(200);
                    assertThat(response.getResult()).isTrue();
                })
                .verifyComplete();

        ArgumentCaptor<RevokedLicense> captor = ArgumentCaptor.forClass(RevokedLicense.class);
        verify(revokedLicenseRepository).save(captor.capture());
        assertThat(captor.getValue().getLicenseId()).isEqualTo(licenseId);
        assertThat(captor.getValue().getReason()).isEqualTo("chargeback");

        InternalWatermarkController internalController = new InternalWatermarkController(downloadLogRepository);
        when(downloadLogRepository.existsByDeliveredFileHash("hash")).thenReturn(Mono.just(true));
        StepVerifier.create(internalController.checkFileHash("hash"))
                .assertNext(response -> {
                    assertThat(response.getCode()).isEqualTo(200);
                    assertThat(response.getResult()).isTrue();
                    assertThat(response.getMessage()).contains("already delivered");
                })
                .verifyComplete();
    }

    @Test
    void watermarkExtractController_ShouldReturnExtractedDataAndHandleNoWatermark() {
        WatermarkExtractController controller = new WatermarkExtractController(extractionService, userServiceClient, productServiceClient);
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        ForensicExtractionService.ExtractionResult result =
                new ForensicExtractionService.ExtractionResult(userId, productId, "time", "device", "hash");
        when(filePart.filename()).thenReturn("asset.txt");
        when(filePart.content()).thenReturn(Flux.just(new DefaultDataBufferFactory().wrap("content".getBytes())));
        when(extractionService.extractIdentity("content".getBytes(), "asset.txt")).thenReturn(result);
        when(userServiceClient.getUserInfo(userId)).thenReturn(ApiResponse.<UserInfoResponse>builder()
                .code(200)
                .result(new UserInfoResponse(userId, "user@example.com", "A", "B", "USER", "ACTIVE"))
                .build());
        when(productServiceClient.getProduct(productId)).thenReturn(ApiResponse.<ProductResponse>builder()
                .code(200)
                .result(new ProductResponse(productId, "Asset", "100", "APPROVED"))
                .build());

        StepVerifier.create(controller.extractWatermark(filePart))
                .assertNext(response -> {
                    assertThat(response.getCode()).isEqualTo(200);
                    assertThat(response.getResult()).containsEntry("userEmail", "user@example.com");
                    assertThat(response.getResult()).containsEntry("productName", "Asset");
                })
                .verifyComplete();

        FilePart empty = mock(FilePart.class);
        when(empty.content()).thenReturn(Flux.empty());
        StepVerifier.create(controller.extractWatermark(empty))
                .assertNext(response -> assertThat(response.getCode()).isEqualTo(400))
                .verifyComplete();

        FilePart noWatermark = mock(FilePart.class);
        when(noWatermark.filename()).thenReturn("plain.txt");
        when(noWatermark.content()).thenReturn(Flux.just(new DefaultDataBufferFactory().wrap("plain".getBytes())));
        when(extractionService.extractIdentity("plain".getBytes(), "plain.txt")).thenReturn(null);
        StepVerifier.create(controller.extractWatermark(noWatermark))
                .assertNext(response -> assertThat(response.getCode()).isEqualTo(404))
                .verifyComplete();
    }

    @Test
    void exceptionHandlers_ShouldMapExpectedStatuses() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        StepVerifier.create(handler.handleRuntimeException(new RuntimeException("Access Denied")))
                .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
                .verifyComplete();
        StepVerifier.create(handler.handleRuntimeException(new RuntimeException("Download Blocked")))
                .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS))
                .verifyComplete();
        StepVerifier.create(handler.handleRuntimeException(new RuntimeException("file not found")))
                .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
                .verifyComplete();
        StepVerifier.create(handler.handleGeneralException(new Exception("boom")))
                .assertNext(response -> assertThat(response.getBody().getMessage()).contains("unexpected"))
                .verifyComplete();

        AppException exception = new AppException(ErrorCode.UNAUTHORIZED);
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(exception.getMessage()).isEqualTo("Unauthorized");
        assertThat(ErrorCode.INTERNAL_SERVER_ERROR.getHttpStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void securityHandlersAndRoleConverter_ShouldWriteResponsesAndMapRoles() {
        JwtAuthenticationEntryPoint entryPoint = new JwtAuthenticationEntryPoint();
        MockServerWebExchange unauthorizedExchange = MockServerWebExchange.from(MockServerHttpRequest.get("/secure"));
        StepVerifier.create(entryPoint.commence(unauthorizedExchange, new BadCredentialsException("bad")))
                .verifyComplete();
        assertThat(unauthorizedExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        JwtAccessDeniedHandler deniedHandler = new JwtAccessDeniedHandler();
        MockServerWebExchange deniedExchange = MockServerWebExchange.from(MockServerHttpRequest.get("/admin"));
        StepVerifier.create(deniedHandler.handle(deniedExchange, new AccessDeniedException("no")))
                .verifyComplete();
        assertThat(deniedExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(60), Map.of("alg", "none"),
                Map.of("realm_access", Map.of("roles", List.of("ADMIN", "SELLER"))));
        StepVerifier.create(new KeyCloakRoleConverter().convert(jwt))
                .expectNext(new SimpleGrantedAuthority("ROLE_ADMIN"))
                .expectNext(new SimpleGrantedAuthority("ROLE_SELLER"))
                .verifyComplete();

        Jwt noRoles = new Jwt("token", Instant.now(), Instant.now().plusSeconds(60), Map.of("alg", "none"), Map.of("sub", "user-123"));
        StepVerifier.create(new KeyCloakRoleConverter().convert(noRoles)).verifyComplete();
    }
}

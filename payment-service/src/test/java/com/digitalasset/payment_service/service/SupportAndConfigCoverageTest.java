package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.InternalProductSettingsClient;
import com.digitalasset.payment_service.client.fallback.CartServiceFallback;
import com.digitalasset.payment_service.client.fallback.ProductServiceFallback;
import com.digitalasset.payment_service.client.fallback.UserServiceFallback;
import com.digitalasset.payment_service.config.JwtAccessDeniedHandler;
import com.digitalasset.payment_service.config.JwtAuthenticationEntryPoint;
import com.digitalasset.payment_service.config.KeyCloakRoleConverter;
import com.digitalasset.payment_service.domain.entity.IdempotencyKey;
import com.digitalasset.payment_service.dto.response.ApiResponse;
import com.digitalasset.payment_service.dto.response.PlatformSettingsResponse;
import com.digitalasset.payment_service.exception.ErrorCode;
import com.digitalasset.payment_service.exception.GlobalExceptionHandler;
import com.digitalasset.payment_service.repository.IdempotencyKeyRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SupportAndConfigCoverageTest {

    @Test
    void fallbackClients_ShouldReturnServiceUnavailableResponses() {
        UUID id = UUID.randomUUID();

        assertThat(new CartServiceFallback().proceedToCheckout().getCode()).isEqualTo(503);
        assertThat(new CartServiceFallback().removeItem("user-123", id).getMessage()).contains("unavailable");
        assertThat(new CartServiceFallback().internalRemoveItem("user-123", "key", id).getCode()).isEqualTo(503);
        assertThat(new ProductServiceFallback().getProduct(id).getCode()).isEqualTo(503);
        assertThat(new ProductServiceFallback().checkProductOwnership(id).isOwned()).isFalse();
        assertThat(new UserServiceFallback().getUserInfo(id).getCode()).isEqualTo(503);
    }

    @Test
    void idempotencyService_ShouldGetSaveAndHashRecords() {
        IdempotencyKeyRepository repository = mock(IdempotencyKeyRepository.class);
        ObjectMapper objectMapper = new ObjectMapper();
        IdempotencyService service = new IdempotencyService(repository, objectMapper);
        IdempotencyKey record = IdempotencyKey.builder().idempotencyKey("key").build();
        when(repository.findByIdempotencyKey("key")).thenReturn(Optional.of(record));

        assertThat(service.getRecord("key")).contains(record);
        service.saveRecord("key", "hash", Map.of("ok", true), 200);

        verify(repository).save(argThat(saved ->
                saved.getIdempotencyKey().equals("key")
                        && saved.getRequestHash().equals("hash")
                        && saved.getResponseCode() == 200
                        && saved.getResponseBody().contains("ok")));
        assertThat(service.calculateHash(null)).isEqualTo("EMPTY");
        assertThat(service.calculateHash(Map.of("a", 1))).isNotBlank();
    }

    @Test
    void platformFeeService_ShouldUseConfiguredCommissionOrDefault() {
        InternalProductSettingsClient client = mock(InternalProductSettingsClient.class);
        PlatformFeeService service = new PlatformFeeService(client);
        PlatformSettingsResponse settings = new PlatformSettingsResponse();
        settings.setCommission(15);
        when(client.getPlatformSettings()).thenReturn(settings).thenThrow(new RuntimeException("down"));

        assertThat(service.getCurrentCommissionRate()).isEqualByComparingTo("0.1500");
        assertThat(service.getCurrentCommissionRate()).isEqualByComparingTo("0.10");
    }

    @Test
    void keycloakRoleConverter_ShouldMapRolesAndFallbackToEmpty() {
        KeyCloakRoleConverter converter = new KeyCloakRoleConverter();
        Jwt jwtWithRoles = new Jwt("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "none"), Map.of("realm_access", Map.of("roles", List.of("ADMIN", "SELLER"))));
        Jwt jwtWithoutRoles = new Jwt("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "none"), Map.of("realm_access", Map.of()));

        Collection<GrantedAuthority> authorities = converter.convert(jwtWithRoles);

        assertThat(authorities).extracting(GrantedAuthority::getAuthority).containsExactlyInAnyOrder("ADMIN", "SELLER");
        assertThat(converter.convert(jwtWithoutRoles)).isEmpty();
    }

    @Test
    void jwtHandlers_ShouldWriteJsonResponses() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse unauthorized = new MockHttpServletResponse();
        MockHttpServletResponse forbidden = new MockHttpServletResponse();

        new JwtAuthenticationEntryPoint().commence(request, unauthorized, new BadCredentialsException("bad"));
        new JwtAccessDeniedHandler().handle(request, forbidden, new AccessDeniedException("denied"));

        assertThat(unauthorized.getStatus()).isEqualTo(401);
        assertThat(unauthorized.getContentAsString()).contains("Login said invalid or expired");
        assertThat(forbidden.getStatus()).isEqualTo(403);
        assertThat(forbidden.getContentAsString()).contains("Access denied");
    }

    @Test
    void globalExceptionHandler_ShouldReturnExpectedStatusCodes() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        ResponseEntity<ApiResponse<Void>> badRequest = handler.handleIllegalArgumentException(new IllegalArgumentException("bad"));
        ResponseEntity<ApiResponse<Void>> conflict = handler.handleIllegalStateException(new IllegalStateException("conflict"));
        ResponseEntity<ApiResponse<Void>> forbidden = handler.handleAccessDeniedException(new AccessDeniedException("denied"));
        ResponseEntity<ApiResponse<Void>> generic = handler.handleGenericException(new RuntimeException("boom"));

        assertThat(badRequest.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(generic.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(generic.getBody().getMessage()).contains("boom");
    }

    @Test
    void errorCodeEnum_ShouldExposeConfiguredValues() {
        assertThat(ErrorCode.INTERNAL_SERVER_ERROR.getCode()).isEqualTo(500);
        assertThat(ErrorCode.UNAUTHORIZED.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ErrorCode.USER_NOT_EXISTED.getMessage()).contains("not existed");
        assertThat(ErrorCode.values()).hasSizeGreaterThan(1);
    }
}

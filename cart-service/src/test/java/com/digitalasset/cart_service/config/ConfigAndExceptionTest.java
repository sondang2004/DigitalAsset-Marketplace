package com.digitalasset.cart_service.config;

import com.digitalasset.cart_service.dto.response.ApiResponse;
import com.digitalasset.cart_service.exception.AlreadyOwnedException;
import com.digitalasset.cart_service.exception.AppException;
import com.digitalasset.cart_service.exception.CartCapacityExceededException;
import com.digitalasset.cart_service.exception.DuplicateProductException;
import com.digitalasset.cart_service.exception.ErrorCode;
import com.digitalasset.cart_service.exception.ErrorResponse;
import com.digitalasset.cart_service.exception.GlobalExceptionHandler;
import com.digitalasset.cart_service.exception.PriceChangedException;
import com.digitalasset.cart_service.exception.ProductUnavailableException;
import com.digitalasset.cart_service.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ConfigAndExceptionTest {

    @Test
    void keycloakRoleConverterReturnsRealmRolesAndHandlesMissingClaims() {
        KeyCloakRoleConverter converter = new KeyCloakRoleConverter();
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("realm_access", Map.of("roles", List.of("ADMIN", "USER")))
                .build();

        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        Collection<GrantedAuthority> missing = converter.convert(Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("user")
                .build());

        assertThat(authorities).extracting(GrantedAuthority::getAuthority).containsExactlyInAnyOrder("ADMIN", "USER");
        assertThat(missing).isEmpty();
    }

    @Test
    void securityConfigExposesJwtAuthenticationConverterUsingKeycloakRoles() {
        SecurityConfig config = new SecurityConfig(mock(JwtDecoderConfiguration.class));

        JwtAuthenticationConverter converter = config.jwtAuthenticationConverter();
        var authentication = converter.convert(Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("realm_access", Map.of("roles", List.of("SELLER")))
                .build());

        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority).contains("SELLER");
    }

    @Test
    void jwtEntryPointAndAccessDeniedHandlerWriteJsonResponses() throws Exception {
        MockHttpServletResponse unauthorized = new MockHttpServletResponse();
        new JwtAuthenticationEntryPoint().commence(
                new MockHttpServletRequest(),
                unauthorized,
                new org.springframework.security.core.AuthenticationException("invalid") {}
        );

        MockHttpServletResponse forbidden = new MockHttpServletResponse();
        new JwtAccessDeniedHandler().handle(
                new MockHttpServletRequest(),
                forbidden,
                new org.springframework.security.access.AccessDeniedException("denied")
        );

        assertThat(unauthorized.getStatus()).isEqualTo(401);
        assertThat(unauthorized.getContentAsString()).contains("\"code\":401", "Login said invalid or expired");
        assertThat(forbidden.getStatus()).isEqualTo(403);
        assertThat(forbidden.getContentAsString()).contains("\"code\":403", "Access denied");
    }

    @Test
    void globalExceptionHandlerMapsDomainExceptionsToExpectedStatuses() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        assertError(handler.handleCartCapacityExceeded(new CartCapacityExceededException("full")),
                HttpStatus.BAD_REQUEST, "CART_CAPACITY_EXCEEDED");
        assertError(handler.handleDuplicateProduct(new DuplicateProductException("duplicate")),
                HttpStatus.BAD_REQUEST, "DUPLICATE_PRODUCT");
        assertError(handler.handleProductUnavailable(new ProductUnavailableException("unavailable")),
                HttpStatus.CONFLICT, "PRODUCT_UNAVAILABLE");
        assertError(handler.handleAlreadyOwned(new AlreadyOwnedException("owned")),
                HttpStatus.FORBIDDEN, "ALREADY_OWNED");
        assertError(handler.handlePriceChanged(new PriceChangedException("changed")),
                HttpStatus.CONFLICT, "PRICE_CHANGED");
        assertError(handler.handleResourceNotFound(new ResourceNotFoundException("missing")),
                HttpStatus.NOT_FOUND, "NOT_FOUND");
        assertError(handler.handleAppException(new AppException(ErrorCode.UNAUTHORIZED)),
                HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
        assertError(handler.handleRuntimeException(new RuntimeException("bad")),
                HttpStatus.BAD_REQUEST, "BAD_REQUEST");
    }

    @Test
    void responseDtosAndSmallConfigsExposeExpectedDefaults() {
        ApiResponse<String> success = ApiResponse.success("ok");
        ApiResponse<String> error = ApiResponse.error("bad");
        ErrorResponse errorResponse = ErrorResponse.builder()
                .code(400)
                .status(400)
                .message("bad")
                .error("Bad Request")
                .path("/api/cart")
                .build();
        JpaAuditingConfig auditingConfig = new JpaAuditingConfig();

        SecurityContextHolder.clearContext();
        assertThat(success.getCode()).isEqualTo(200);
        assertThat(success.getResult()).isEqualTo("ok");
        assertThat(error.getCode()).isEqualTo(400);
        assertThat(error.getMessage()).isEqualTo("bad");
        assertThat(errorResponse.getPath()).isEqualTo("/api/cart");
        assertThat(auditingConfig.auditorProvider().getCurrentAuditor()).contains("system");

        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("alice", "password"));
        assertThat(auditingConfig.auditorProvider().getCurrentAuditor()).contains("alice");
        SecurityContextHolder.clearContext();

        KeycloakConfig keycloakConfig = new KeycloakConfig();
        ReflectionTestUtils.setField(keycloakConfig, "serverUrl", "http://localhost:8080");
        ReflectionTestUtils.setField(keycloakConfig, "realm", "digital-asset");
        ReflectionTestUtils.setField(keycloakConfig, "clientId", "cart-service");
        ReflectionTestUtils.setField(keycloakConfig, "clientSecret", "secret");
        assertThat(keycloakConfig.keycloak()).isNotNull();
        assertThat(new OpenApiConfig()).isNotNull();
    }

    @SuppressWarnings("unchecked")
    private static void assertError(ResponseEntity<Object> response, HttpStatus status, String code) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        Map<String, Object> body = (Map<String, Object>) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("status")).isEqualTo(status.value());
        assertThat(body.get("code")).isEqualTo(code);
    }
}

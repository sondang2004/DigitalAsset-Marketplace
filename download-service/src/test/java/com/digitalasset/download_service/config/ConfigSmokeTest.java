package com.digitalasset.download_service.config;

import com.digitalasset.download_service.DownloadServiceApplication;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.reactive.CorsConfigurationSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ConfigSmokeTest {

    @Test
    void appAndSmallConfigBeans_ShouldInstantiate() {
        assertThat(DownloadServiceApplication.class).isNotNull();
        assertThat(new AppConfig().objectMapper()).isNotNull();
        assertThat(new OpenApiConfig()).isNotNull();

        JwtConfig jwtConfig = new JwtConfig();
        ReflectionTestUtils.setField(jwtConfig, "jwkSetUri", "http://localhost/realms/test/certs");
        assertThat(jwtConfig.reactiveJwtDecoder()).isNotNull();

        KeycloakConfig keycloakConfig = new KeycloakConfig();
        ReflectionTestUtils.setField(keycloakConfig, "serverUrl", "http://localhost:8080");
        ReflectionTestUtils.setField(keycloakConfig, "realm", "digital-asset");
        ReflectionTestUtils.setField(keycloakConfig, "clientId", "client");
        ReflectionTestUtils.setField(keycloakConfig, "clientSecret", "secret");
        assertThat(keycloakConfig.getRealm()).isEqualTo("digital-asset");
        assertThat(keycloakConfig.keycloak()).isNotNull();
    }

    @Test
    void securityConfig_ShouldExposeConvertersAndCorsConfiguration() {
        SecurityConfig config = new SecurityConfig(mock(ReactiveJwtDecoder.class));

        assertThat(config.jwtAuthenticationConverter()).isNotNull();
        assertThat(config.grantedAuthoritiesExtractor()).isNotNull();
        CorsConfigurationSource corsSource = config.corsConfigurationSource();

        assertThat(corsSource).isNotNull();
    }
}

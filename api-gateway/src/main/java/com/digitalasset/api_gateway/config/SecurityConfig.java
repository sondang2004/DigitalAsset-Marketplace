package com.digitalasset.api_gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
//import java.util.List;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeExchange((authorize) -> authorize
                        .pathMatchers(
                                "/auth/swagger-ui/**",
                                "/auth/v3/api-docs/**",

                                "/actuator/**",
                                "/realms/digital-asset/protocol/openid-connect/**",

                                "/auth/api/auth/register",
                                "/auth/api/users/health",
                                "/auth/api/users/check-email/**",
                                "/auth/api/users/check-username/**",

                                "/fallback/**"
                        ).permitAll()

                        // Admin endpoints require ADMIN role
                        .pathMatchers("/api/admin/**").hasAuthority("ROLE_ADMIN")

                        // Seller endpoints require SELLER role
                        .pathMatchers("/api/seller/**").hasAuthority("ROLE_SELLER")

                        // Buyer endpoints require BUYER role
                        .pathMatchers("/api/buyer/**").hasAuthority("ROLE_BUYER")

                        // All other endpoints require authentication
                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwkSetUri("http://localhost:8081/realms/digital-asset/protocol/openid-connect/certs")
                        )
                )
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.asList(
                "http://localhost:3000",  // React frontend
                "http://localhost:8081",  // Keycloak
                "http://localhost:8080"   // API Gateway itself
        ));
        configuration.setAllowedMethods(Arrays.asList(
                "GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"
        ));
        configuration.setAllowedHeaders(Arrays.asList(
                "Authorization",
                "Content-Type",
                "X-Requested-With",
                "Accept",
                "Origin",
                "Access-Control-Request-Method",
                "Access-Control-Request-Headers"
        ));
        configuration.setExposedHeaders(Arrays.asList(
                "Access-Control-Allow-Origin",
                "Access-Control-Allow-Credentials"
        ));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public ReactiveJwtDecoder jwtDecoder() {
        return NimbusReactiveJwtDecoder.withJwkSetUri(
                "http://localhost:8081/realms/digital-asset/protocol/openid-connect/certs"
        ).build();
    }
}
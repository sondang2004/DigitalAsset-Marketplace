package com.digitalasset.api_gateway.config;

import com.digitalasset.api_gateway.configuration.JwtServerAuthenticationEntryPoint;
import org.springframework.cloud.gateway.filter.headers.ForwardedHeadersFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.Arrays;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
//                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeExchange(exchange -> exchange
                        .pathMatchers("/internal/**").denyAll() // Block internal routes
                        .pathMatchers(
                                "/actuator/health",
                                "/actuator/info",

                                // Swagger
                                "/swagger-ui/**",
                                "/v3/api-docs/**",

                                // Keycloak
                                "/realms/**",
                                "/protocol/**",

                                // PRODUCT SERVICE PUBLIC APIS
                                "/product/api/v1/categories",
                                "/product/api/v1/public/**",
                                "/product/api/v1/recommendations/**",
                                "/product/api/v1/products/*/reviews",
                                "/product/api/v1/products/*/rating",

                                // PAYMENT SERVICE PUBLIC APIS
                                "/payment/api/v1/seller/top-sellers/**",
                                "/payment/api/v1/public/**",

                                // USER SERVICE PUBLIC APIS
                                "/user/api/v1/users",
                                "/uploads/**"
                        ).permitAll()
                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtDecoder(reactiveJwtDecoder()))
                        .authenticationEntryPoint(new JwtServerAuthenticationEntryPoint())
                        .accessDeniedHandler(new JwtAccessDeniedHandler())
                )
                .build();
    }

    @Bean
    public ReactiveJwtDecoder reactiveJwtDecoder() {
        // Sử dụng JWK từ Keycloak
        String jwkSetUri = "http://keycloak:8080/realms/digital-asset/protocol/openid-connect/certs";
        return NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.asList(
                "http://localhost:5173",
                "http://localhost:3000"
        ));
        configuration.setAllowedMethods(Arrays.asList(
                "GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"
        ));
        configuration.setAllowedHeaders(Arrays.asList("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public ForwardedHeadersFilter forwardedHeadersFilter() {
        return new ForwardedHeadersFilter();
    }
}
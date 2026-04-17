package com.digitalasset.payment_service.config;

import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import java.text.ParseException;

@Configuration
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtDecoderConfiguration implements JwtDecoder {

    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:http://keycloak:8080/realms/digital-asset/protocol/openid-connect/certs}")
    private String jwkSetUri;

    private JwtDecoder jwtDecoder;

    private JwtDecoder getDecoder() {
        if (jwtDecoder == null) {
            jwtDecoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        }
        return jwtDecoder;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        try {
            return getDecoder().decode(token);
        } catch (Exception e) {
            log.error("JWT decode failed: {}", e.getMessage());
            throw new JwtException("Invalid JWT token: " + e.getMessage());
        }
    }
}

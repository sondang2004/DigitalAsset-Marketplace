package com.digitalasset.product_service.util;

import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

//Tạo token giả
public class JwtTestUtil {
    public static Jwt createJwt(String subject, String... roles) {
        return new Jwt(
                "test-token",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256", "typ", "JWT"),
                Map.of(
                        "sub", subject,
                        "realm_access", Map.of("roles", roles)
                )
        );
    }
    public static Jwt sellerJwt() {
        return createJwt(UUID.randomUUID().toString(), "SELLER");
    }
    public static Jwt buyerJwt() {
        return createJwt(UUID.randomUUID().toString(), "BUYER");
    }

    public static Jwt adminJwt() {
        return createJwt(UUID.randomUUID().toString(), "ADMIN");
    }
}

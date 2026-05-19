package com.digitalasset.api_gateway.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.net.InetSocketAddress;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = {RateLimitConfig.class})
class RateLimitConfigTest {

    @Autowired
    @Qualifier("ipKeyResolver")
    private KeyResolver ipKeyResolver;

    @Autowired
    @Qualifier("userKeyResolver")
    private KeyResolver userKeyResolver;

    @Autowired
    @Qualifier("apiKeyResolver")
    private KeyResolver apiKeyResolver;

    @Test
    void ipKeyResolverShouldReturnClientIp() {

        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/test")
                        .remoteAddress(
                                new InetSocketAddress(
                                        "192.168.1.100",
                                        8080
                                )
                        )
                        .build()
        );

        StepVerifier.create(ipKeyResolver.resolve(exchange))
                .expectNext("192.168.1.100")
                .verifyComplete();
    }

    @Test
    void userKeyResolverShouldFallbackToAnonymous() {

        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/test").build()
        );

        StepVerifier.create(userKeyResolver.resolve(exchange))
                .expectNext("anonymous")
                .verifyComplete();
    }

    @Test
    void apiKeyResolverShouldReturnApiKeyFromHeader() {

        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/test")
                        .header("X-API-Key", "my-secret-key")
                        .build()
        );

        StepVerifier.create(apiKeyResolver.resolve(exchange))
                .expectNext("my-secret-key")
                .verifyComplete();
    }

    @Test
    void apiKeyResolverShouldReturnNoApiKeyWhenHeaderMissing() {

        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/test").build()
        );

        StepVerifier.create(apiKeyResolver.resolve(exchange))
                .expectNext("no-api-key")
                .verifyComplete();
    }
}
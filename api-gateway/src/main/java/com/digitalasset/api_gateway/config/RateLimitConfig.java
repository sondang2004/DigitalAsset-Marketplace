package com.digitalasset.api_gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

import java.util.Objects;

@Configuration
public class RateLimitConfig {
    @Bean
    @Primary
    public KeyResolver ipKeyResolver() {
        return exchange -> {
            String ipAddress = Objects.requireNonNull(
                    exchange.getRequest().getRemoteAddress()
            ).getAddress().getHostAddress();

            return Mono.just(ipAddress);
        };
    }
    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> {
            return exchange.getPrincipal()
                    .map(principal -> {
                        if (principal instanceof org.springframework.security.core.Authentication) {
                            return ((org.springframework.security.core.Authentication) principal).getName();
                        }
                        return principal.getName();
                    })
                    .defaultIfEmpty("anonymous");
        };
    }
    @Bean
    public KeyResolver apiKeyResolver() {
        return exchange -> {
            String apiKey = exchange.getRequest().getHeaders().getFirst("X-API-Key");
            if (apiKey != null && !apiKey.isEmpty()) {
                return Mono.just(apiKey);
            }
            return Mono.just("no-api-key");
        };
    }
}

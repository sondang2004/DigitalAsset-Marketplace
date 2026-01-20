package com.digitalasset.api_gateway.filter;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Component
@Slf4j

public class AuthorizationFilter extends AbstractGatewayFilterFactory<AuthorizationFilter.Config> {
    public AuthorizationFilter() {
        super(Config.class);
    }
    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            return ReactiveSecurityContextHolder.getContext()
                    .map(SecurityContext::getAuthentication)
                    .flatMap(authentication -> {
                        if (authentication == null || !authentication.isAuthenticated()) {
                            return unauthorized(exchange, "User not authenticated");
                        }

                        List<String> userRoles = authentication.getAuthorities()
                                .stream()
                                .map(authority -> authority.getAuthority())
                                .toList();

                        log.debug("User roles {}", userRoles);

                        boolean hasRequiredRoles = config.getRequiredRoles().stream()
                                .anyMatch(requiredRole ->
                                        userRoles.contains("ROLE_" + requiredRole) ||
                                        userRoles.contains(requiredRole)
                                );
                        if (!hasRequiredRoles) {
                            return forbidden(exchange, "Insufficient permissions");
                        }
                        log.debug("Authorization successful for path: {}", exchange.getRequest().getPath());

                        return chain.filter(exchange);
                    })
                    .switchIfEmpty(Mono.defer(() -> {
                        log.warn("No security context found");
                        return unauthorized(exchange, "No security context");
                    }));
        };
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().add("Content-Type", "application/json");

        String body = String.format("{\"error\": \"Unauthorized\", \"message\": \"%s\", \"timestamp\": %d}",
                message, System.currentTimeMillis());

        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse()
                        .bufferFactory()
                        .wrap(body.getBytes()))
        );
    }

    private Mono<Void> forbidden(ServerWebExchange exchange, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
        exchange.getResponse().getHeaders().add("Content-Type", "application/json");

        String body = String.format("{\"error\": \"Forbidden\", \"message\": \"%s\", \"timestamp\": %d}",
                message, System.currentTimeMillis());

        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse()
                        .bufferFactory()
                        .wrap(body.getBytes()))
        );
    }

    @Data
    public static class Config {
        private List<String> requiredRoles;

        public Config() {
            this.requiredRoles = List.of();
        }
    }

    @Override
    public List<String> shortcutFieldOrder() {
        return List.of("requiredRoles");
    }
}

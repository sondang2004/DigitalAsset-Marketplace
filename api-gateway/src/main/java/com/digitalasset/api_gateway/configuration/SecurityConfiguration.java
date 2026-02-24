package com.digitalasset.api_gateway.configuration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
@Slf4j
public class SecurityConfiguration {

        private static final String[] WHITE_LIST = {
                        "/actuator/health",
                        "/actuator/info",
                        "/profile/api/v1/**"
        };

        @Bean
        public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
                http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                                .cors(Customizer.withDefaults())
                                .authorizeExchange(exchange -> exchange
                                                .pathMatchers(WHITE_LIST).permitAll()
                                                .anyExchange().authenticated())
                                .oauth2ResourceServer(oauth2 ->
                                        oauth2.jwt(Customizer.withDefaults())
                                                .authenticationEntryPoint(new JwtServerAuthenticationEntryPoint()));
                return http.build();
        }
}

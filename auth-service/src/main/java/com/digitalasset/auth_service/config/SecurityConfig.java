package com.digitalasset.auth_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())

                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())

                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/swagger-ui.html"
                        ).permitAll()

                        .requestMatchers("/actuator/**").permitAll()

                        .requestMatchers(
                                "/api/auth/register",
                                "/api/auth/validate",
                                "/api/auth/keycloak-info"
                        ).permitAll()

                        .requestMatchers(
                                "/api/users/health",
                                "/api/users/check-username/**",
                                "/api/users/check-email/**"
                        ).permitAll()

                        .anyRequest().authenticated()
                );

        return http.build();
    }
}

package com.digitalasset.download_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorProvider")
public class JpaAuditingConfig {
    @Bean
    public AuditorAware<String> auditorProvider() {
        return () -> {
            return Optional.ofNullable(SecurityContextHolder.getContext()
                            .getAuthentication())
                    .map(authentication -> {
                        if (authentication.getPrincipal() instanceof String) {
                            return (String) authentication.getPrincipal();
                        }
                        return "system";
                    })
                    .or(() -> Optional.of("system"));
        };
    }
}

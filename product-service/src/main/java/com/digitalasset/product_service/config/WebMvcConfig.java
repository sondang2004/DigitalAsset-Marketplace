package com.digitalasset.product_service.config;

import com.digitalasset.product_service.interceptor.RateLimitInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final RateLimitInterceptor rateLimitInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Apply rate limiting specifically to file upload and update endpoints for
        // products
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/v1/seller/products/*/files", "/api/v1/seller/products/files/*");
    }
}

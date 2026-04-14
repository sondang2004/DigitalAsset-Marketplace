package com.digitalasset.api_gateway.configuration;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayRouterConfiguration {

        @Bean
        public RouteLocator routeLocator(RouteLocatorBuilder builder) {

                return builder.routes()
                                .route("product-service", r -> r
                                        .path("/product/**")
                                        .uri("http://digital-asset-product:8083")
                                )
                                .route("user-service", r -> r
                                        .path("/user/**")
                                        .uri("http://digital-asset-user:8082")
                                )
                                .route("cart-service", r -> r
                                        .path("/cart/**")
                                        .uri("http://digital-asset-cart:8084")
                                )
                                .route("download-service", r -> r
                                        .path("/download/**")
                                        .uri("http://digital-asset-download:8085")
                                )
                                .route("payment-service", r -> r
                                        .path("/payment/**")
                                        .uri("http://digital-asset-payment:8086")
                                )
                                .route("keycloak", r -> r
                                        .path("/realms/**")
                                        .uri("http://keycloak:8080")
                                )
                                .build();
        }

}

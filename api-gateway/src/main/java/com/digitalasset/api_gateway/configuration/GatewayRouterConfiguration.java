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
                                .route(r -> r.path("/product/**")
                                                .uri("lb://PRODUCT-SERVICE"))
                                .route(r -> r.path("/profile/api/v1/**")
                                                .uri("lb://USER-SERVICE"))
                                .route(r -> r.path("/file/**")
                                                .uri("lb://FILE-SERVICE"))
                                .build();
        }

}

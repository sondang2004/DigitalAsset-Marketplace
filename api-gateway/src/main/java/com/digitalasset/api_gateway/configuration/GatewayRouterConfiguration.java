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
//                                .route(r -> r.path("/product/**")
//                                                .uri("lb://PRODUCT-SERVICE"))
                                .route("user-service", r -> r
                                        .path("/user/**")
                                        .uri("http://digital-asset-user:8082")
                                )
//                                .route(r -> r.path("/file/**")
//                                                .uri("lb://FILE-SERVICE"))
                                .build();
        }

}

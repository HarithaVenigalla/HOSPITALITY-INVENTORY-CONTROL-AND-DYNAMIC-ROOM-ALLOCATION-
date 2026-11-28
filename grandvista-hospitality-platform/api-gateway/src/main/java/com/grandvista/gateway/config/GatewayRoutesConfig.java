package com.grandvista.gateway.config;

import com.grandvista.gateway.filter.JwtAuthenticationGatewayFilterFactory;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayRoutesConfig {

    private final JwtAuthenticationGatewayFilterFactory authFilterFactory;

    public GatewayRoutesConfig(JwtAuthenticationGatewayFilterFactory authFilterFactory) {
        this.authFilterFactory = authFilterFactory;
    }

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                // 1. Auth Service Public Routes (Registration & Login)
                .route("auth-service-public", r -> r
                        .path("/api/v1/auth/**")
                        .uri("lb://auth-service"))

                // 2. Room Service Admin Routes (Creation, Modification, Pricing Rules)
                .route("room-service-admin", r -> r
                        .path("/api/v1/rooms/admin/**")
                        .filters(f -> f.filter(authFilterFactory.apply(new JwtAuthenticationGatewayFilterFactory.Config("ADMIN"))))
                        .uri("lb://room-service"))

                // 3. Room Service Public/Guest Routes (Browse rooms, availability search)
                .route("room-service-public", r -> r
                        .path("/api/v1/rooms/**")
                        .uri("lb://room-service"))

                // 4. Booking Service Admin Routes
                .route("booking-service-admin", r -> r
                        .path("/api/v1/bookings/admin/**")
                        .filters(f -> f.filter(authFilterFactory.apply(new JwtAuthenticationGatewayFilterFactory.Config("ADMIN"))))
                        .uri("lb://booking-service"))

                // 5. Booking Service User/Guest Routes (Create booking, my bookings, get status)
                .route("booking-service-user", r -> r
                        .path("/api/v1/bookings/**")
                        .filters(f -> f.filter(authFilterFactory.apply(new JwtAuthenticationGatewayFilterFactory.Config(""))))
                        .uri("lb://booking-service"))

                // 6. Payment Service Routes (Protected)
                .route("payment-service", r -> r
                        .path("/api/v1/payments/**")
                        .filters(f -> f.filter(authFilterFactory.apply(new JwtAuthenticationGatewayFilterFactory.Config(""))))
                        .uri("lb://payment-service"))

                .build();
    }
}


package com.grandvista.gateway.filter;

import com.grandvista.gateway.util.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// NEW: Verify 401 Unauthorized handling at API Gateway
class JwtAuthenticationGatewayFilterFactoryTest {

    private JwtAuthenticationGatewayFilterFactory filterFactory;

    @BeforeEach
    void setUp() {
        JwtUtils jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "jwtSecret", "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970");
        filterFactory = new JwtAuthenticationGatewayFilterFactory(jwtUtils);
    }

    @Test
    @DisplayName("Test Case 6: Missing Authorization header returns 401 Unauthorized")
    void missingAuthorizationHeader_Returns401() {
        GatewayFilter filter = filterFactory.apply(new JwtAuthenticationGatewayFilterFactory.Config(""));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/bookings").build()
        );
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }

    @Test
    @DisplayName("Test Case 6b: Invalid JWT token returns 401 Unauthorized")
    void invalidJwtToken_Returns401() {
        GatewayFilter filter = filterFactory.apply(new JwtAuthenticationGatewayFilterFactory.Config(""));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/payments/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token")
                        .build()
        );
        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(chain, never()).filter(any());
    }
}

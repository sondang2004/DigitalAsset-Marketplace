package com.digitalasset.api_gateway.config;

import com.digitalasset.api_gateway.configuration.JwtServerAuthenticationEntryPoint;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.AuthenticationException;
import reactor.test.StepVerifier;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServerAuthenticationEntryPointTest {

    private final JwtServerAuthenticationEntryPoint entryPoint = new JwtServerAuthenticationEntryPoint();

    @Test
    void shouldReturnUnauthorizedWithJsonBody() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/test").build()
        );
        AuthenticationException exception = new AuthenticationException("Invalid token") {};

        StepVerifier.create(entryPoint.commence(exchange, exception))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getHeaders().getContentType().toString())
                .contains("application/json");

        // Đọc body từ DataBuffer
        String bodyString = DataBufferUtils.join(exchange.getResponse().getBody())
                .map(dataBuffer -> {
                    byte[] bytes = new byte[dataBuffer.readableByteCount()];
                    dataBuffer.read(bytes);
                    DataBufferUtils.release(dataBuffer);
                    return new String(bytes, StandardCharsets.UTF_8);
                })
                .block();

        assertThat(bodyString).contains("\"error\":\"unauthorized\"");
        assertThat(bodyString).contains("\"status\":401");
        assertThat(bodyString).contains("\"path\":\"/api/test\"");
        assertThat(bodyString).contains("Invalid token");
    }
}
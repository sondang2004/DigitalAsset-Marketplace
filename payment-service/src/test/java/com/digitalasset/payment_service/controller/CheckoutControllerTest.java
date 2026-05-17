package com.digitalasset.payment_service.controller;

import com.digitalasset.payment_service.domain.entity.IdempotencyKey;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import com.digitalasset.payment_service.dto.response.OrderResponse;
import com.digitalasset.payment_service.service.CheckoutService;
import com.digitalasset.payment_service.service.IdempotencyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_controller_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "stripe.secret-key=sk_test",
        "stripe.publishable-key=pk_test",
        "stripe.webhook-secret=whsec_test",
        "keycloak.server-url=http://localhost:8080",
        "keycloak.realm=digital-asset"
})
class CheckoutControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CheckoutService checkoutService;

    @MockitoBean
    private IdempotencyService idempotencyService;

    @Test
    @WithMockUser
    void processCheckout_WhenNewIdempotencyKey_ShouldProcessAndCacheResponse() throws Exception {
        OrderResponse orderResponse = OrderResponse.builder()
                .id(UUID.randomUUID())
                .status(OrderStatus.PENDING)
                .totalAmount(new BigDecimal("110000"))
                .build();

        when(idempotencyService.calculateHash("user-123")).thenReturn("hash-123");
        when(idempotencyService.getRecord("idem-1")).thenReturn(Optional.empty());
        when(checkoutService.processCheckout("user-123")).thenReturn(orderResponse);

        mockMvc.perform(post("/api/v1/payments/checkout")
                        .with(jwt().jwt(jwt -> jwt.subject("user-123")))
                        .header("X-Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Checkout processed successfully"))
                .andExpect(jsonPath("$.result.status").value("PENDING"))
                .andExpect(jsonPath("$.result.totalAmount").value(110000));

        verify(checkoutService).processCheckout("user-123");
        verify(idempotencyService).saveRecord("idem-1", "hash-123", orderResponse, 200);
    }

    @Test
    @WithMockUser
    void processCheckout_WhenCachedRequestMatches_ShouldReplayResponse() throws Exception {
        IdempotencyKey cached = IdempotencyKey.builder()
                .idempotencyKey("idem-1")
                .requestHash("hash-123")
                .responseCode(200)
                .responseBody("""
                        {"id":"11111111-1111-1111-1111-111111111111","status":"PENDING","totalAmount":110000}
                        """)
                .build();

        when(idempotencyService.calculateHash("user-123")).thenReturn("hash-123");
        when(idempotencyService.getRecord("idem-1")).thenReturn(Optional.of(cached));

        mockMvc.perform(post("/api/v1/payments/checkout")
                        .with(jwt().jwt(jwt -> jwt.subject("user-123")))
                        .header("X-Idempotency-Key", "idem-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").value("Replayed from idempotency cache"))
                .andExpect(jsonPath("$.result.status").value("PENDING"));

        verify(checkoutService, never()).processCheckout(anyString());
        verify(idempotencyService, never()).saveRecord(anyString(), anyString(), any(), anyInt());
    }

    @Test
    @WithMockUser
    void processCheckout_WhenIdempotencyKeyHasDifferentPayload_ShouldReturnBadRequestBody() throws Exception {
        IdempotencyKey cached = IdempotencyKey.builder()
                .idempotencyKey("idem-1")
                .requestHash("old-hash")
                .responseCode(200)
                .responseBody("{}")
                .build();

        when(idempotencyService.calculateHash("user-123")).thenReturn("hash-123");
        when(idempotencyService.getRecord("idem-1")).thenReturn(Optional.of(cached));

        mockMvc.perform(post("/api/v1/payments/checkout")
                        .with(jwt().jwt(jwt -> jwt.subject("user-123")))
                        .header("X-Idempotency-Key", "idem-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("Idempotency key used with different payload"));

        verify(checkoutService, never()).processCheckout(anyString());
    }
}

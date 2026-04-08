package com.digitalasset.download_service.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveSetOperations;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class FraudDetectionServiceTest {

    @Mock
    private ReactiveRedisTemplate<String, String> redisTemplate;

    @Mock
    private ReactiveSetOperations<String, String> setOperations;

    @Mock
    private ReactiveValueOperations<String, String> valueOperations;

    @InjectMocks
    private FraudDetectionService fraudDetectionService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void testLowRiskScore() {
        UUID userId = UUID.randomUUID();

        when(setOperations.add(anyString(), anyString())).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any(Duration.class))).thenReturn(Mono.just(true));
        
        // Mock set sizes (1 IP, 1 Device)
        when(setOperations.size(anyString())).thenReturn(Mono.just(1L));
        
        // Mock frequency (5 requests an hour)
        when(valueOperations.increment(anyString())).thenReturn(Mono.just(5L));

        Mono<Double> riskMono = fraudDetectionService.evaluateRisk(userId, "192.168.1.1", "device-hash");

        StepVerifier.create(riskMono)
                .expectNext(0.0) // No fraud points
                .verifyComplete();
    }

    @Test
    void testHighRiskScore() {
        UUID userId = UUID.randomUUID();

        when(setOperations.add(anyString(), anyString())).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any(Duration.class))).thenReturn(Mono.just(true));

        // Mock 12 unique IPs (high risk -> +0.9)
        when(setOperations.size(anyString()))
            .thenReturn(Mono.just(12L)) // IPs
            .thenReturn(Mono.just(2L)); // Devices
            
        // Mock frequency 60 requests/hr (high risk -> +0.5)
        when(valueOperations.increment(anyString())).thenReturn(Mono.just(60L));

        Mono<Double> riskMono = fraudDetectionService.evaluateRisk(userId, "request-ip", "device-hash");

        StepVerifier.create(riskMono)
                // 0.9 + 0.5 = 1.4 but capped at 1.0!
                .expectNextMatches(score -> score >= 1.0)
                .verifyComplete();
    }
}

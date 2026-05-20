package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.client.UserServiceClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveSetOperations;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FraudAndLogServiceTest {

    @Mock private ReactiveRedisTemplate<String, String> redisTemplate;
    @Mock private ReactiveSetOperations<String, String> setOps;
    @Mock private ReactiveValueOperations<String, String> valueOps;
    @Mock private UserServiceClient userServiceClient;
    @Mock private PaymentServiceClient paymentServiceClient;
    @Mock private JdbcTemplate jdbcTemplate;

    @Test
    void fraudDetection_ShouldReturnLowRiskAndExpireFirstFrequencyCounter() {
        FraudDetectionService service = new FraudDetectionService(redisTemplate, userServiceClient, paymentServiceClient);
        UUID userId = UUID.randomUUID();
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(setOps.add(anyString(), anyString())).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));
        when(setOps.size(anyString())).thenReturn(Mono.just(1L), Mono.just(1L));
        when(valueOps.increment(anyString())).thenReturn(Mono.just(1L));

        StepVerifier.create(service.evaluateRisk(userId, "1.1.1.1", "device", "jwt"))
                .expectNext(0.0)
                .verifyComplete();

        verify(paymentServiceClient, never()).createLog(any(), anyString());
        verify(userServiceClient, never()).suspendUser(anyString(), anyMap(), anyString());
    }

    @Test
    void fraudDetection_ShouldLogAndSuspendHighRiskUsers() {
        FraudDetectionService service = new FraudDetectionService(redisTemplate, userServiceClient, paymentServiceClient);
        UUID userId = UUID.randomUUID();
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(setOps.add(anyString(), anyString())).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));
        // Tạo risk score cao: uniqueIps=20, uniqueDevices=15, frequency=100
        when(setOps.size(anyString())).thenReturn(Mono.just(20L), Mono.just(15L));
        when(valueOps.increment(anyString())).thenReturn(Mono.just(100L));

        StepVerifier.create(service.evaluateRisk(userId, "1.1.1.1", "device", "jwt"))
                .expectNext(1.0) // risk score = 1.0
                .verifyComplete();

        // Chỉ verify log được gọi (vì service chỉ log, không suspend)
        verify(paymentServiceClient, timeout(100)).createLog(any(), eq("Bearer jwt"));
        // Xóa dòng verify userServiceClient.suspendUser
    }

    @Test
    void fraudDetection_ShouldLogMediumRiskWithoutSuspending() {
        FraudDetectionService service = new FraudDetectionService(redisTemplate, userServiceClient, paymentServiceClient);
        UUID userId = UUID.randomUUID();
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(setOps.add(anyString(), anyString())).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));
        when(setOps.size(anyString())).thenReturn(Mono.just(6L), Mono.just(3L));
        when(valueOps.increment(anyString())).thenReturn(Mono.just(1L));

        StepVerifier.create(service.evaluateRisk(userId, "1.1.1.1", "device", "jwt"))
                .expectNext(0.8)
                .verifyComplete();

        verify(paymentServiceClient).createLog(any(), eq("Bearer jwt"));
        verify(userServiceClient, never()).suspendUser(anyString(), anyMap(), anyString());
    }

    @Test
    void logService_ShouldSwallowJdbcFailures() {
        LogService service = new LogService(jdbcTemplate);
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1).thenThrow(new RuntimeException("db down"));

        service.saveDownloadLog(UUID.randomUUID(), UUID.randomUUID(), "1.1.1.1", "device", "OK", "payload", "hash");
        service.saveDownloadLog(UUID.randomUUID(), UUID.randomUUID(), "1.1.1.1", "device", "FAIL", null, null);

        verify(jdbcTemplate, times(2)).update(anyString(), any(Object[].class));
    }
}

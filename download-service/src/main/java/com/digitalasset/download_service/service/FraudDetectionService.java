package com.digitalasset.download_service.service;

import com.digitalasset.download_service.client.PaymentServiceClient;
import com.digitalasset.download_service.client.UserServiceClient;
import com.digitalasset.download_service.dto.request.SecurityLogRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class FraudDetectionService {

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final UserServiceClient userServiceClient;
    private final PaymentServiceClient paymentServiceClient;

    // Risk thresholds
    private static final double SUSPEND_THRESHOLD = 0.9;
    private static final double BLOCK_THRESHOLD = 0.7;

    public FraudDetectionService(ReactiveRedisTemplate<String, String> redisTemplate,
                                 UserServiceClient userServiceClient,
                                 PaymentServiceClient paymentServiceClient) {
        this.redisTemplate = redisTemplate;
        this.userServiceClient = userServiceClient;
        this.paymentServiceClient = paymentServiceClient;
    }

    public Mono<Double> evaluateRisk(UUID userId, String ipAddress, String deviceFingerprint, String token) {
        String ipVelocityKey = "fraud:ip_velocity:" + userId.toString();
        String deviceVelocityKey = "fraud:device_velocity:" + userId.toString();
        String freqKey = "fraud:download_freq:" + userId.toString();

        return Mono.zip(
                trackAndCountMetrics(ipVelocityKey, ipAddress),
                trackAndCountMetrics(deviceVelocityKey, deviceFingerprint),
                trackFrequency(freqKey)
        ).flatMap(tuple -> {
            long uniqueIps = tuple.getT1();
            long uniqueDevices = tuple.getT2();
            long frequency = tuple.getT3();

            double riskScore = calculateRiskScore(uniqueIps, uniqueDevices, frequency);

            if(riskScore > BLOCK_THRESHOLD) {
                SecurityLogRequest logRequest = SecurityLogRequest.builder()
                        .userId(userId.toString())
                        .action("SUSPICIOUS")
                        .ipAddress(ipAddress)
                        .deviceFingerprint(deviceFingerprint)
                        .riskScore(riskScore)
                        .status(riskScore > SUSPEND_THRESHOLD ? "BLOCKED" : "ALLOWED")
                        .reason(String.format("Risk score %.2f (IPs=%d, devices=%d, freq=%d)", riskScore, uniqueIps, uniqueDevices, frequency))
                        .build();
                paymentServiceClient.createLog(logRequest, "Bearer " + token);
            }
            if (riskScore > SUSPEND_THRESHOLD) {
                log.warn("Auto-suspending user {} due to high risk score: {}", userId, riskScore);
                return suspendUser(userId).thenReturn(riskScore);
            }

            return Mono.just(riskScore);
        });
    }

    private Mono<Long> trackAndCountMetrics(String key, String value) {
        return redisTemplate.opsForSet().add(key, value)
                .then(redisTemplate.expire(key, Duration.ofHours(24)))
                .then(redisTemplate.opsForSet().size(key));
    }

    private Mono<Long> trackFrequency(String key) {
        return redisTemplate.opsForValue().increment(key)
                .flatMap(count -> {
                    if (count == 1) {
                        return redisTemplate.expire(key, Duration.ofHours(1)).thenReturn(count);
                    }
                    return Mono.just(count);
                });
    }

    private double calculateRiskScore(long uniqueIps, long uniqueDevices, long frequency) {
        double score = 0.0;

        // IP Velocity rules
        if (uniqueIps > 10)
            score += 0.9;
        else if (uniqueIps > 5)
            score += 0.5;
        else if (uniqueIps > 2)
            score += 0.2;

        // Device Velocity rules
        if (uniqueDevices > 5)
            score += 0.5;
        else if (uniqueDevices > 2)
            score += 0.3;

        // Frequency rules
        if (frequency > 50)
            score += 0.5;
        else if (frequency > 20)
            score += 0.3;

        return Math.min(score, 1.0);
    }

    private Mono<Void> suspendUser(UUID userId) {
        return Mono.fromRunnable(() -> {
            try {
                userServiceClient.suspendUser(userId.toString(), Map.of(
                        "reason", "Auto-suspended due to suspicious activity (risk score > " + SUSPEND_THRESHOLD + ")"
                ));
                log.info("User {} suspended automatically", userId);
            } catch (Exception e) {
                log.error("Failed to auto-suspend user {}", userId, e);
            }
        });
    }
}
package com.digitalasset.download_service.service;

import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.UUID;

@Service
public class FraudDetectionService {

    private final ReactiveRedisTemplate<String, String> redisTemplate;

    // Risk thresholds
    private static final double SUSPEND_THRESHOLD = 0.9;
    private static final double BLOCK_THRESHOLD = 0.7;

    public FraudDetectionService(ReactiveRedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Records a download attempt's IP and evaluates the risk score based on IP
     * velocity.
     * 
     * @return Risk Score (0.0 to 1.0)
     */
    public Mono<Double> evaluateRisk(UUID userId, String ipAddress, String deviceFingerprint) {
        String ipVelocityKey = "fraud:ip_velocity:" + userId.toString();
        String deviceVelocityKey = "fraud:device_velocity:" + userId.toString();
        String freqKey = "fraud:download_freq:" + userId.toString();

        return Mono.zip(
                trackAndCountMetrics(ipVelocityKey, ipAddress),
                trackAndCountMetrics(deviceVelocityKey, deviceFingerprint),
                trackFrequency(freqKey)).map(tuple -> {
                    long uniqueIps = tuple.getT1();
                    long uniqueDevices = tuple.getT2();
                    long frequency = tuple.getT3();

                    return calculateRiskScore(uniqueIps, uniqueDevices, frequency);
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
}

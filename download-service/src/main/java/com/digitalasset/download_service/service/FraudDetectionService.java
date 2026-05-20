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

    private static final double SUSPEND_THRESHOLD = 0.9;
    private static final double BLOCK_THRESHOLD = 0.7;
    private static final Duration TEMP_BLOCK_TTL = Duration.ofMinutes(30);

    public FraudDetectionService(ReactiveRedisTemplate<String, String> redisTemplate,
                                 UserServiceClient userServiceClient,
                                 PaymentServiceClient paymentServiceClient) {
        this.redisTemplate = redisTemplate;
        this.userServiceClient = userServiceClient;
        this.paymentServiceClient = paymentServiceClient;
    }

    public Mono<Double> evaluateRisk(UUID userId, String ipAddress, String deviceFingerprint, String token) {
        String tempBlockKey = "temp_block:" + userId;

        // 1. Kiểm tra xem user có đang bị block tạm thời không
        return redisTemplate.hasKey(tempBlockKey)
                .flatMap(blocked -> {
                    if (blocked) {
                        return Mono.error(new RuntimeException("Temporarily blocked. Please try again later."));
                    }
                    // 2. Tính toán rủi ro
                    return computeRisk(userId, ipAddress, deviceFingerprint, token, tempBlockKey);
                });
    }

    private Mono<Double> computeRisk(UUID userId, String ipAddress, String deviceFingerprint, String token, String tempBlockKey) {
        String ipVelocityKey = "fraud:ip_velocity:" + userId;
        String deviceVelocityKey = "fraud:device_velocity:" + userId;
        String freqKey = "fraud:download_freq:" + userId;

        return Mono.zip(
                trackAndCountMetrics(ipVelocityKey, ipAddress),
                trackAndCountMetrics(deviceVelocityKey, deviceFingerprint),
                trackFrequency(freqKey)
        ).flatMap(tuple -> {
            long uniqueIps = tuple.getT1();
            long uniqueDevices = tuple.getT2();
            long frequency = tuple.getT3();

            double riskScore = calculateRiskScore(uniqueIps, uniqueDevices, frequency);

            // Ghi log nếu vượt ngưỡng BLOCK (0.7)
            if (riskScore > BLOCK_THRESHOLD) {
                SecurityLogRequest logRequest = SecurityLogRequest.builder()
                        .userId(userId.toString())
                        .action("SUSPICIOUS")
                        .ipAddress(ipAddress)
                        .deviceFingerprint(deviceFingerprint)
                        .riskScore(riskScore)
                        .status(riskScore > SUSPEND_THRESHOLD ? "BLOCKED" : "ALLOWED")
                        .reason(String.format("Risk score %.2f (IPs=%d, devices=%d, freq=%d)",
                                riskScore, uniqueIps, uniqueDevices, frequency))
                        .build();
                paymentServiceClient.createLog(logRequest, "Bearer " + token);
            }

            // Xử lý theo ngưỡng
            if (riskScore > SUSPEND_THRESHOLD) {
                // > 0.9: trả về score để caller xử lý suspend (không block tạm)
                log.warn("High risk score {} for user {} -> will be suspended", riskScore, userId);
                return Mono.just(riskScore);
            } else if (riskScore > BLOCK_THRESHOLD) {
                // 0.7 < riskScore <= 0.9: block tạm thời 30 phút
                return redisTemplate.opsForValue()
                        .set(tempBlockKey, "1", TEMP_BLOCK_TTL)
                        .then(Mono.error(new RuntimeException("Temporarily blocked for 30 minutes due to unusual activity.")));
            } else {
                // riskScore <= 0.7: bình thường
                return Mono.just(riskScore);
            }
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

        if (uniqueIps > 10) score += 0.9;
        else if (uniqueIps > 5) score += 0.5;
        else if (uniqueIps > 2) score += 0.2;

        if (uniqueDevices > 5) score += 0.5;
        else if (uniqueDevices > 2) score += 0.3;

        if (frequency > 50) score += 0.5;
        else if (frequency > 20) score += 0.3;

        return Math.min(score, 1.0);
    }
}
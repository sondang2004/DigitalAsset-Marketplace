package com.digitalasset.download_service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LogService {
    private final JdbcTemplate jdbcTemplate;

    public void saveDownloadLog(UUID userId, UUID productId, String ipAddress, String deviceFingerprint,
                                String status, String fingerprintPayload, String deliveredFileHash) {
        try {
            String sql = "INSERT INTO download_logs (id, user_id, product_id, ip_address, device_fingerprint, timestamp, status, fingerprint_payload, delivered_file_hash) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
            int inserted = jdbcTemplate.update(sql,
                    UUID.randomUUID(),
                    userId,
                    productId,
                    ipAddress,
                    deviceFingerprint,
                    LocalDateTime.now(),
                    status,
                    fingerprintPayload,
                    deliveredFileHash);
            if (inserted > 0) {
                log.info("Download log inserted via JDBC, hash: {}", deliveredFileHash);
            } else {
                log.warn("No rows inserted for log");
            }
        } catch (Exception e) {
            log.error("Failed to insert download log via JDBC", e);
        }
    }
}

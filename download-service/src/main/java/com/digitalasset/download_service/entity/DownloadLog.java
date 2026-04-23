package com.digitalasset.download_service.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("download_logs")
public class DownloadLog {

    @Id
    private UUID id;

    @Column("user_id")
    private UUID userId;

    @Column("product_id")
    private UUID productId;

    @Column("ip_address")
    private String ipAddress;

    @Column("device_fingerprint")
    private String deviceFingerprint;

    @Column("timestamp")
    private LocalDateTime timestamp;

    @Column("status")
    private String status;

    @Column("fingerprint_payload")
    private String fingerprintPayload;

    @Column("delivered_file_hash")
    private String deliveredFileHash;
}

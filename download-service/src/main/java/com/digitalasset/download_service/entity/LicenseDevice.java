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
@Table("license_devices")
public class LicenseDevice {
    @Id
    private UUID id;
    @Column("license_id")
    private UUID licenseId;
    @Column("user_id")
    private UUID userId;
    @Column("product_id")
    private UUID productId;
    @Column("device_fingerprint")
    private String deviceFingerprint;
    @Column("assigned_at")
    private LocalDateTime assignedAt;
}

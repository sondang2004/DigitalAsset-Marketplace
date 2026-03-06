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
@Table("revoked_licenses")
public class RevokedLicense {

    @Id
    @Column("license_id")
    private UUID licenseId;

    @Column("revoked_at")
    private LocalDateTime revokedAt;

    @Column("reason")
    private String reason;
}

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
@Table("download_limits")
public class DownloadLimit {

    @Id
    private UUID id;

    @Column("user_id")
    private UUID userId;

    @Column("product_id")
    private UUID productId;

    @Column("download_count")
    private Integer downloadCount;

    @Column("last_download_time")
    private LocalDateTime lastDownloadTime;
}

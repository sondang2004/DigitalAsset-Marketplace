package com.digitalasset.product_service.entity;

import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "file_scan_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FileScanLog {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "file_uuid", nullable = false)
    private UUID fileUuid;

    @Column(name = "scan_engine", length = 50)
    private String scanEngine; // e.g., "ClamAV"

    @Column(name = "previous_status", length = 20)
    private String previousStatus;

    @Column(name = "new_status", length = 20, nullable = false)
    private String newStatus;

    @Column(columnDefinition = "TEXT")
    private String details; // e.g., error messages, virus signatures

    @Column(name = "created_at", updatable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;
}

package com.digitalasset.product_service.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import com.digitalasset.product_service.entity.FileStatus;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "product_files")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder

public class FileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "uuid", nullable = false)
    private UUID uuid;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    @JsonIgnore
    private Product product;

    @Column(name = "file_type", length = 20)
    private String fileType; // PRODUCT_ARCHIVE, THUMBNAIL, PREVIEW

    @Column(name = "stored_filename", nullable = false)
    private String storedFilename;

    @Column(name = "original_filename", nullable = false)
    private String originalFilename;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Column(name = "original_file_url", length = 1000)
    private String originalFileUrl;

    @Column(name = "watermark_url", length = 1000)
    private String watermarkUrl;

    @Column(name = "resized_url", length = 1000)
    private String resizedUrl;

    @Column(name = "security_status", length = 20)
    @Builder.Default
    private String securityStatus = "SCANNING"; // SCANNING, CLEAN, INFECTED

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private FileStatus status = FileStatus.ACTIVE;

    @Column(name = "storage_bucket", length = 50)
    private String storageBucket;

    @Column(name = "file_hash", length = 64)
    private String fileHash; // SHA-256 checksum

    @Column(name = "encrypted_asset_key", length = 500)
    private String encryptedAssetKey; // KMS encrypted AES key for this specific file

    @Column(name = "object_key", length = 500)
    private String objectKey;

    @Column(name = "scan_date")
    private LocalDateTime scanDate;

    @Column(name = "scan_engine", length = 50)
    private String scanEngine;

    @CreationTimestamp
    @Column(name = "uploaded_at", updatable = false)
    private LocalDateTime uploadedAt;
}

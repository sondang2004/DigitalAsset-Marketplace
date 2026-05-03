package com.digitalasset.payment_service.domain.entity;

import com.digitalasset.payment_service.domain.enums.ReportStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "reports")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Report {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 50)
    private String type; // COPYRIGHT, SPAM, FRAUD, ABUSE, OTHER

    @Column(name = "target_user_id")
    private String targetUserId;

    @Column(name = "target_user_email")
    private String targetUserEmail;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "evidence_file_url", length = 1000)
    private String evidenceFileUrl;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String reason;

    @Column(name = "reporter_user_id", nullable = false)
    private String reporterUserId;

    @Column(name = "reporter_email")
    private String reporterEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReportStatus status;

    @Column(name = "resolved_by")
    private String resolvedBy;

    @Column(name = "resolution_note")
    private String resolutionNote;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;
}

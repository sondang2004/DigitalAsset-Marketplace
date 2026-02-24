package com.digitalasset.user_service.security.entity;

import com.digitalasset.user_service.identity.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_devices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserDevice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(length = 256, nullable = false)
    private String deviceHash;

    @Column(length = 255)
    private String deviceName;

    @Column(columnDefinition = "TEXT")
    private String userAgent;

    @Column(nullable = false)
    @Builder.Default
    private Double riskScore = 0.0;

    private LocalDateTime firstSeen;
    private LocalDateTime lastSeen;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    @Builder.Default
    private DeviceStatus status = DeviceStatus.ACTIVE;
}

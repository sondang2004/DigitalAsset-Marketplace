package com.digitalasset.payment_service.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "seller_stats", indexes = {
        @Index(name = "idx_seller_stats_total_earnings", columnList = "total_earnings DESC"),
        @Index(name = "idx_seller_stats_total_sold", columnList = "total_items_sold DESC"),
        @Index(name = "idx_seller_stats_seller_id", columnList = "seller_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SellerStats {
    @Id
    @Column(name = "seller_id", nullable = false)
    private UUID sellerId;

    @Column(name = "total_items_sold")
    @Builder.Default
    private Long totalItemsSold = 0L;

    @Column(name = "total_earnings", precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal totalEarnings = BigDecimal.ZERO;

    @Column(name = "total_orders")
    @Builder.Default
    private Long totalOrders = 0L;

    @Column(name = "unique_customers")
    @Builder.Default
    private Long uniqueCustomers = 0L;

    @Column(name = "average_rating")
    @Builder.Default
    private Double averageRating = 0.0;

    @Column(name = "total_reviews")
    @Builder.Default
    private Long totalReviews = 0L;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}

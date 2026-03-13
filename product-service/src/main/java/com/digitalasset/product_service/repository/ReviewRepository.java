package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReviewRepository extends JpaRepository<Review, UUID> {
    List<Review> findByProductId(UUID productId);

    boolean existsByProductIdAndUserId(UUID productId, String userId);
    @Query("""
        SELECT AVG(r.rating)
        FROM Review r
        WHERE r.productId = :productId
    """)
    Double getAverageRating(UUID productId);

    @Query("""
        SELECT COUNT(r)
        FROM Review r
        WHERE r.productId = :productId
    """)
    Long countReviews(UUID productId);
}

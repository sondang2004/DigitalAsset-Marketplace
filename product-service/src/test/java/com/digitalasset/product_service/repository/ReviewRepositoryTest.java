package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.entity.Review;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ReviewRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ReviewRepository reviewRepository;

    private UUID productId1;
    private UUID productId2;
    private String userId1 = "user1";
    private String userId2 = "user2";

    @BeforeEach
    void setUp() {
        productId1 = UUID.randomUUID();
        productId2 = UUID.randomUUID();

        // Tạo product để tránh lỗi foreign key? Thực tế Review không có FK, nên không cần.
        // Chỉ cần persist các review trực tiếp.

        Review r1 = Review.builder()
                .productId(productId1)
                .userId(userId1)
                .rating(5)
                .comment("Great!")
                .verifiedPurchase(true)
                .createdAt(LocalDateTime.now().minusDays(1))
                .build();
        Review r2 = Review.builder()
                .productId(productId1)
                .userId(userId2)
                .rating(4)
                .comment("Good")
                .verifiedPurchase(true)
                .createdAt(LocalDateTime.now())
                .build();
        Review r3 = Review.builder()
                .productId(productId2)
                .userId(userId1)
                .rating(3)
                .comment("Average")
                .verifiedPurchase(false)
                .createdAt(LocalDateTime.now())
                .build();

        entityManager.persist(r1);
        entityManager.persist(r2);
        entityManager.persist(r3);
        entityManager.flush();
    }

    @Test
    void findByProductId() {
        List<Review> reviews = reviewRepository.findByProductId(productId1);
        assertThat(reviews).hasSize(2);
        assertThat(reviews).extracting(Review::getUserId).containsExactlyInAnyOrder(userId1, userId2);
    }

    @Test
    void existsByProductIdAndUserId_True() {
        boolean exists = reviewRepository.existsByProductIdAndUserId(productId1, userId1);
        assertThat(exists).isTrue();
    }

    @Test
    void existsByProductIdAndUserId_False() {
        boolean exists = reviewRepository.existsByProductIdAndUserId(productId1, "unknown");
        assertThat(exists).isFalse();
    }

    @Test
    void getAverageRating() {
        Double avg = reviewRepository.getAverageRating(productId1);
        // ratings: 5 và 4 → avg = 4.5
        assertThat(avg).isEqualTo(4.5);
    }

    @Test
    void getAverageRating_NoReviews_ReturnsNull() {
        Double avg = reviewRepository.getAverageRating(UUID.randomUUID());
        assertThat(avg).isNull();
    }

    @Test
    void countReviews() {
        Long count = reviewRepository.countReviews(productId1);
        assertThat(count).isEqualTo(2L);
    }

    @Test
    void countReviews_NoReviews_ReturnsZero() {
        Long count = reviewRepository.countReviews(UUID.randomUUID());
        assertThat(count).isZero();
    }
}
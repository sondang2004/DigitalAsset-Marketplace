package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.entity.ReviewLog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ReviewLogRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ReviewLogRepository reviewLogRepository;

    private Product product;
    private UUID adminId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        product = Product.builder()
                .sellerId(UUID.randomUUID())
                .title("Test Product")
                .description("Desc")
                .price(BigDecimal.TEN)
                .status(ProductStatus.APPROVED)
                .build();
        entityManager.persist(product);

        ReviewLog log1 = ReviewLog.builder()
                .product(product)
                .adminId(adminId)
                .action("APPROVED")
                .build();
        ReviewLog log2 = ReviewLog.builder()
                .product(product)
                .adminId(adminId)
                .action("REJECTED")
                .reason("Bad quality")
                .build();
        entityManager.persist(log1);
        entityManager.persist(log2);
        entityManager.flush();
    }

    @Test
    void findByProductId_ReturnsLogs() {
        List<ReviewLog> logs = reviewLogRepository.findByProductId(product.getId());
        assertThat(logs).hasSize(2);
        assertThat(logs).extracting(ReviewLog::getAction).containsExactlyInAnyOrder("APPROVED", "REJECTED");
    }
}
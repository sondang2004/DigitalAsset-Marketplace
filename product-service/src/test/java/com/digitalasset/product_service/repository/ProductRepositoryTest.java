package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.Category;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ProductRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ProductRepository productRepository;

    private Category category;
    private UUID sellerId1;
    private UUID sellerId2;

    @BeforeEach
    void setUp() {
        category = new Category();
        category.setName("Electronics");
        entityManager.persist(category);

        sellerId1 = UUID.randomUUID();
        sellerId2 = UUID.randomUUID();

        Product p1 = Product.builder()
                .sellerId(sellerId1)
                .category(category)
                .title("iPhone 15")
                .description("Latest phone")
                .price(BigDecimal.valueOf(999))
                .status(ProductStatus.APPROVED)
                .tags(Set.of("phone", "apple"))
                .build();
        Product p2 = Product.builder()
                .sellerId(sellerId1)
                .category(category)
                .title("iPad Pro")
                .description("Tablet")
                .price(BigDecimal.valueOf(1200))
                .status(ProductStatus.PENDING)
                .tags(Set.of("tablet", "apple"))
                .build();
        Product p3 = Product.builder()
                .sellerId(sellerId2)
                .category(category)
                .title("Samsung TV")
                .description("55 inch")
                .price(BigDecimal.valueOf(800))
                .status(ProductStatus.APPROVED)
                .build();
        entityManager.persist(p1);
        entityManager.persist(p2);
        entityManager.persist(p3);
        entityManager.flush();
    }

    @Test
    void findByTitleContainingIgnoreCase() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> page = productRepository.findByTitleContainingIgnoreCase("iphone", pageable);
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getTitle()).isEqualTo("iPhone 15");
    }

    @Test
    void findBySellerId() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> page = productRepository.findBySellerId(sellerId1, pageable);
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Product::getTitle)
                .containsExactlyInAnyOrder("iPhone 15", "iPad Pro");
    }

    @Test
    void findByStatus() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> approved = productRepository.findByStatus(ProductStatus.APPROVED, pageable);
        assertThat(approved.getTotalElements()).isEqualTo(2);
        assertThat(approved.getContent()).extracting(Product::getStatus)
                .containsOnly(ProductStatus.APPROVED);
    }

    @Test
    void findByStatusAndTitleContainingIgnoreCase() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> page = productRepository.findByStatusAndTitleContainingIgnoreCase(
                ProductStatus.APPROVED, "samsung", pageable);
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getTitle()).isEqualTo("Samsung TV");
    }

    @Test
    void findByStatusAndCategoryId() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> page = productRepository.findByStatusAndCategoryId(
                ProductStatus.APPROVED, category.getId(), pageable);
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Product::getTitle)
                .containsExactlyInAnyOrder("iPhone 15", "Samsung TV");
    }

    @Test
    void findByStatusAndTitleContainingIgnoreCaseAndCategoryId() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Product> page = productRepository.findByStatusAndTitleContainingIgnoreCaseAndCategoryId(
                ProductStatus.APPROVED, "phone", category.getId(), pageable);
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getTitle()).isEqualTo("iPhone 15");
    }
}
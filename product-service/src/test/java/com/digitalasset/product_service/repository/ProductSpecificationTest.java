package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.dto.request.ProductSearchRequest;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.repository.specification.ProductSpecification;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductSpecificationTest {

    @Mock private Root<Product> root;
    @Mock private CriteriaQuery<?> query;
    @Mock private CriteriaBuilder cb;

    @Mock private Path<ProductStatus> statusPath;
    @Mock private Path<String> titlePath;
    @Mock private Path<String> descriptionPath;
    @Mock private Path<BigDecimal> pricePath;
    @Mock private Path<UUID> sellerIdPath;
    @Mock private Path<LocalDateTime> createdAtPath;

    @Mock private Join<Product, Object> categoryJoin;
    @Mock private Path<UUID> categoryIdPath;

    @Mock private Join<Product, String> tagsJoin;

    @Mock private Expression<String> lowerTitleExpression;
    @Mock private Expression<String> lowerDescriptionExpression;

    @BeforeEach
    void setUp() {

        lenient().when(root.<ProductStatus>get("status"))
                .thenReturn(statusPath);

        lenient().when(root.<String>get("title"))
                .thenReturn(titlePath);

        lenient().when(root.<String>get("description"))
                .thenReturn(descriptionPath);

        lenient().when(root.<BigDecimal>get("price"))
                .thenReturn(pricePath);

        lenient().when(root.<UUID>get("sellerId"))
                .thenReturn(sellerIdPath);

        lenient().when(root.<LocalDateTime>get("createdAt"))
                .thenReturn(createdAtPath);

        lenient().when(root.<Product, String>join("tags"))
                .thenReturn(tagsJoin);

        lenient().when(root.<Object>get("category"))
                .thenReturn(categoryJoin);

        lenient().when(categoryJoin.<UUID>get("id"))
                .thenReturn(categoryIdPath);

        lenient().when(cb.lower(titlePath))
                .thenReturn(lowerTitleExpression);

        lenient().when(cb.lower(descriptionPath))
                .thenReturn(lowerDescriptionExpression);
    }

    @Test
    void filterBy_WithStatus() {

        ProductSearchRequest request = ProductSearchRequest.builder()
                .status(ProductStatus.APPROVED)
                .build();

        Predicate statusPredicate = mock(Predicate.class);
        Predicate finalPredicate = mock(Predicate.class);

        when(cb.equal(statusPath, ProductStatus.APPROVED))
                .thenReturn(statusPredicate);

        when(cb.and(any(Predicate[].class)))
                .thenReturn(finalPredicate);

        Specification<Product> spec = ProductSpecification.filterBy(request);

        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isSameAs(finalPredicate);

        verify(cb).equal(statusPath, ProductStatus.APPROVED);
        verify(cb).and(any(Predicate[].class));
    }

    @Test
    void filterBy_WithQuery() {

        ProductSearchRequest request = ProductSearchRequest.builder()
                .query("test")
                .build();

        Predicate titlePredicate = mock(Predicate.class);
        Predicate descriptionPredicate = mock(Predicate.class);
        Predicate orPredicate = mock(Predicate.class);
        Predicate finalPredicate = mock(Predicate.class);

        when(cb.like(lowerTitleExpression, "%test%"))
                .thenReturn(titlePredicate);

        when(cb.like(lowerDescriptionExpression, "%test%"))
                .thenReturn(descriptionPredicate);

        when(cb.or(titlePredicate, descriptionPredicate))
                .thenReturn(orPredicate);

        when(cb.and(any(Predicate[].class)))
                .thenReturn(finalPredicate);

        Specification<Product> spec = ProductSpecification.filterBy(request);

        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isSameAs(finalPredicate);

        verify(cb).lower(titlePath);
        verify(cb).lower(descriptionPath);

        verify(cb).like(lowerTitleExpression, "%test%");
        verify(cb).like(lowerDescriptionExpression, "%test%");

        verify(cb).or(titlePredicate, descriptionPredicate);
    }

    @Test
    void filterBy_WithCategoryId() {

        UUID categoryId = UUID.randomUUID();

        ProductSearchRequest request = ProductSearchRequest.builder()
                .categoryId(categoryId)
                .build();

        Predicate categoryPredicate = mock(Predicate.class);
        Predicate finalPredicate = mock(Predicate.class);

        when(cb.equal(categoryIdPath, categoryId))
                .thenReturn(categoryPredicate);

        when(cb.and(any(Predicate[].class)))
                .thenReturn(finalPredicate);

        Specification<Product> spec = ProductSpecification.filterBy(request);

        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isSameAs(finalPredicate);

        verify(cb).equal(categoryIdPath, categoryId);
    }

    @Test
    void filterBy_WithPriceRange() {

        ProductSearchRequest request = ProductSearchRequest.builder()
                .minPrice(BigDecimal.TEN)
                .maxPrice(BigDecimal.valueOf(100))
                .build();

        Predicate minPredicate = mock(Predicate.class);
        Predicate maxPredicate = mock(Predicate.class);
        Predicate finalPredicate = mock(Predicate.class);

        when(cb.greaterThanOrEqualTo(pricePath, BigDecimal.TEN))
                .thenReturn(minPredicate);

        when(cb.lessThanOrEqualTo(pricePath, BigDecimal.valueOf(100)))
                .thenReturn(maxPredicate);

        when(cb.and(any(Predicate[].class)))
                .thenReturn(finalPredicate);

        Specification<Product> spec = ProductSpecification.filterBy(request);

        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isSameAs(finalPredicate);

        verify(cb).greaterThanOrEqualTo(pricePath, BigDecimal.TEN);
        verify(cb).lessThanOrEqualTo(pricePath, BigDecimal.valueOf(100));
    }

    @Test
    void filterBy_WithTags() {

        ProductSearchRequest request = ProductSearchRequest.builder()
                .tags(List.of("tag1", "tag2"))
                .build();

        Predicate tagPredicate = mock(Predicate.class);
        Predicate finalPredicate = mock(Predicate.class);

        when(tagsJoin.in(anyCollection()))
                .thenReturn(tagPredicate);

        when(cb.and(any(Predicate[].class)))
                .thenReturn(finalPredicate);

        Specification<Product> spec = ProductSpecification.filterBy(request);

        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isSameAs(finalPredicate);

        verify(root).join("tags");
        verify(tagsJoin).in(anyCollection());
        verify(query).distinct(true);
    }

    @Test
    void filterBy_WithWithinDays() {

        ProductSearchRequest request = ProductSearchRequest.builder()
                .withinDays(7)
                .build();

        Predicate datePredicate = mock(Predicate.class);
        Predicate finalPredicate = mock(Predicate.class);

        when(cb.greaterThanOrEqualTo(
                eq(createdAtPath),
                any(LocalDateTime.class)
        )).thenReturn(datePredicate);

        when(cb.and(any(Predicate[].class)))
                .thenReturn(finalPredicate);

        Specification<Product> spec = ProductSpecification.filterBy(request);

        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isSameAs(finalPredicate);

        verify(cb).greaterThanOrEqualTo(
                eq(createdAtPath),
                any(LocalDateTime.class)
        );
    }

    @Test
    void filterBy_WithSellerId() {

        UUID sellerId = UUID.randomUUID();

        ProductSearchRequest request = ProductSearchRequest.builder()
                .sellerId(sellerId)
                .build();

        Predicate sellerPredicate = mock(Predicate.class);
        Predicate finalPredicate = mock(Predicate.class);

        when(cb.equal(sellerIdPath, sellerId))
                .thenReturn(sellerPredicate);

        when(cb.and(any(Predicate[].class)))
                .thenReturn(finalPredicate);

        Specification<Product> spec = ProductSpecification.filterBy(request);

        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isSameAs(finalPredicate);

        verify(cb).equal(sellerIdPath, sellerId);
    }

    @Test
    void filterBy_WithMultipleFilters_CombinesAll() {

        ProductSearchRequest request = ProductSearchRequest.builder()
                .status(ProductStatus.APPROVED)
                .query("test")
                .minPrice(BigDecimal.ONE)
                .build();

        Predicate statusPredicate = mock(Predicate.class);
        Predicate titlePredicate = mock(Predicate.class);
        Predicate descPredicate = mock(Predicate.class);
        Predicate queryPredicate = mock(Predicate.class);
        Predicate minPricePredicate = mock(Predicate.class);
        Predicate finalPredicate = mock(Predicate.class);

        when(cb.equal(statusPath, ProductStatus.APPROVED))
                .thenReturn(statusPredicate);

        when(cb.like(lowerTitleExpression, "%test%"))
                .thenReturn(titlePredicate);

        when(cb.like(lowerDescriptionExpression, "%test%"))
                .thenReturn(descPredicate);

        when(cb.or(titlePredicate, descPredicate))
                .thenReturn(queryPredicate);

        when(cb.greaterThanOrEqualTo(pricePath, BigDecimal.ONE))
                .thenReturn(minPricePredicate);

        when(cb.and(any(Predicate[].class)))
                .thenReturn(finalPredicate);

        Specification<Product> spec = ProductSpecification.filterBy(request);

        Predicate result = spec.toPredicate(root, query, cb);

        assertThat(result).isSameAs(finalPredicate);

        verify(cb).equal(statusPath, ProductStatus.APPROVED);

        verify(cb).like(lowerTitleExpression, "%test%");
        verify(cb).like(lowerDescriptionExpression, "%test%");

        verify(cb).greaterThanOrEqualTo(pricePath, BigDecimal.ONE);

        verify(cb).and(any(Predicate[].class));
    }
}
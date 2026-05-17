package com.digitalasset.product_service.repository.specification;

import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.dto.request.ProductSearchRequest;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ProductSpecification {

    public static Specification<Product> filterBy(ProductSearchRequest request) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Status is typically required for public search (e.g. APPROVED)
            if (request.getStatus() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), request.getStatus()));
            }

            // Keyword search across Title and Description
            if (request.getQuery() != null && !request.getQuery().trim().isEmpty()) {
                String likePattern = "%" + request.getQuery().trim().toLowerCase() + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("title")), likePattern),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("description")), likePattern)));
            }

            // Category Filter
            if (request.getCategoryId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("category").get("id"), request.getCategoryId()));
            }

            // Price Range
            if (request.getMinPrice() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("price"), request.getMinPrice()));
            }
            if (request.getMaxPrice() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("price"), request.getMaxPrice()));
            }

            // Tag Filter (Product has a Set<String> tags)
            if (request.getTags() != null && !request.getTags().isEmpty()) {
                Join<Product, String> tagsJoin = root.join("tags");
                predicates.add(tagsJoin.in(request.getTags()));
                query.distinct(true); // Needed because of the collection join
            }

            if (request.getWithinDays() != null && request.getWithinDays() > 0) {
                LocalDateTime fromDate = LocalDateTime.now().minusDays(request.getWithinDays());
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), fromDate));
            }

            if (request.getSellerId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("sellerId"), request.getSellerId()));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}

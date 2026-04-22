package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {
    Page<Product> findByTitleContainingIgnoreCase(String title, Pageable pageable);

    Page<Product> findBySellerId(UUID sellerId, Pageable pageable);

    Page<Product> findByStatus(ProductStatus status, Pageable pageable);

    Page<Product> findByStatusAndTitleContainingIgnoreCase(ProductStatus status, String title, Pageable pageable);
    Page<Product> findByStatusAndCategoryId(ProductStatus status, UUID categoryId, Pageable pageable);
    Page<Product> findByStatusAndTitleContainingIgnoreCaseAndCategoryId(ProductStatus status, String title, UUID categoryId, Pageable pageable);

}

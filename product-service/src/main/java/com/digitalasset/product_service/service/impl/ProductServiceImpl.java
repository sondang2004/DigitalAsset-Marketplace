package com.digitalasset.product_service.service.impl;

import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.dto.request.CreateProductRequest;
import com.digitalasset.product_service.dto.request.UpdateProductRequest;
import com.digitalasset.product_service.dto.response.OwnershipResponse;
import com.digitalasset.product_service.entity.Category;
import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.exception.ErrorCode;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.entity.ReviewLog;
import com.digitalasset.product_service.repository.CategoryRepository;
import com.digitalasset.product_service.repository.ProductRepository;
import com.digitalasset.product_service.repository.ReviewLogRepository;
import com.digitalasset.product_service.service.MinioService;
import com.digitalasset.product_service.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ReviewLogRepository reviewLogRepository;
    private final PaymentServiceClient paymentServiceClient;
    private final MinioService minioService;

    @Override
    @Transactional(readOnly = true)
    public Page<Product> listProducts(String title, Pageable pageable) {
        if (title != null && !title.trim().isEmpty()) {
            return productRepository.findByTitleContainingIgnoreCase(title.trim(), pageable);
        }
        return productRepository.findAll(pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> searchProducts(com.digitalasset.product_service.dto.request.ProductSearchRequest searchRequest,
            Pageable pageable) {
        return productRepository.findAll(
                com.digitalasset.product_service.repository.specification.ProductSpecification.filterBy(searchRequest),
                pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Product getProductById(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));
    }

    @Override
    @Transactional
    public Product createProduct(CreateProductRequest request, UUID sellerId) {
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));

        Product product = Product.builder()
                .sellerId(sellerId)
                .category(category)
                .title(request.getTitle())
                .description(request.getDescription())
                .price(request.getPrice())
                .tags(request.getTags())
                .demoUrl(request.getDemoUrl())
                // Status defaults to PENDING in the entity builder
                .build();

        return productRepository.save(product);
    }

    @Override
    @Transactional
    public Product updateProduct(UUID id, UUID sellerId, UpdateProductRequest request) {
        Product existingProduct = getProductById(id);

        if (!existingProduct.getSellerId().equals(sellerId)) {
            throw new AppException(ErrorCode.UNAUTHORIZED_ACTION);
        }

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));

        existingProduct.setTitle(request.getTitle());
        existingProduct.setDescription(request.getDescription());
        existingProduct.setPrice(request.getPrice());
        existingProduct.setCategory(category);
        existingProduct.setTags(request.getTags());
        existingProduct.setDemoUrl(request.getDemoUrl());

        // Security workflow: Any update resets the product to PENDING for re-review
        existingProduct.setStatus(ProductStatus.PENDING);
        existingProduct.setApprovedAt(null);
        existingProduct.setApprovedBy(null);

        return productRepository.save(existingProduct);
    }

    @Override
    @Transactional
    public void deleteProduct(UUID id, UUID sellerId) {
        Product existingProduct = getProductById(id);

        if (!existingProduct.getSellerId().equals(sellerId)) {
            throw new AppException(ErrorCode.UNAUTHORIZED_ACTION);
        }

        if (existingProduct.getFiles() != null) {
            for (com.digitalasset.product_service.entity.FileEntity file : existingProduct.getFiles()) {
                if (file.getStorageBucket() != null && file.getObjectKey() != null) {
                    try {
                        minioService.deleteObjectFromBucket(file.getStorageBucket(), file.getObjectKey());
                    } catch (Exception e) {
                        log.error("Failed to delete file from MinIO during product deletion: {}", file.getObjectKey(),
                                e);
                    }
                }
                if (file.getStoredFilename() != null && file.getStorageBucket() == null) {
                    try {
                        String baseName = file.getStoredFilename().replace("original_", "");
                        minioService.deleteObject(file.getStoredFilename());
                        minioService.deleteObject("watermark_" + baseName);
                        minioService.deleteObject("resized_" + baseName);
                    } catch (Exception e) {
                        log.error("Failed to delete legacy file from MinIO during product deletion", e);
                    }
                }
            }
        }

        productRepository.delete(existingProduct);
    }

    @Override
    @Transactional(readOnly = true)
    public OwnershipResponse checkOwnership(UUID productId, String userId) {
        boolean owned = paymentServiceClient.checkOwnership(
                productId,
                userId);
        return new OwnershipResponse(owned);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> getPendingProducts(Pageable pageable) {
        return productRepository.findByStatus(ProductStatus.PENDING, pageable);
    }

    @Override
    @Transactional
    public Product approveProduct(UUID productId, UUID adminId) {
        Product product = getProductById(productId);

        if (product.getStatus() != ProductStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_PRODUCT_STATE);
        }

        product.setStatus(ProductStatus.APPROVED);
        product.setApprovedAt(java.time.LocalDateTime.now());
        product.setApprovedBy(adminId);

        Product savedProduct = productRepository.save(product);

        ReviewLog reviewLog = ReviewLog.builder()
                .product(savedProduct)
                .adminId(adminId)
                .action("APPROVED")
                .build();
        reviewLogRepository.save(reviewLog);

        return savedProduct;
    }

    @Override
    @Transactional
    public Product rejectProduct(UUID productId, UUID adminId, String reason) {
        Product product = getProductById(productId);

        if (product.getStatus() != ProductStatus.PENDING) {
            throw new AppException(ErrorCode.INVALID_PRODUCT_STATE);
        }

        product.setStatus(ProductStatus.REJECTED);
        Product savedProduct = productRepository.save(product);

        ReviewLog reviewLog = ReviewLog.builder()
                .product(savedProduct)
                .adminId(adminId)
                .action("REJECTED")
                .reason(reason)
                .build();
        reviewLogRepository.save(reviewLog);

        return savedProduct;
    }
}

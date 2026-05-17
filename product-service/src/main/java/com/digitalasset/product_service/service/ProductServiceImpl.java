package com.digitalasset.product_service.service;

import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.client.UserServiceClient;
import com.digitalasset.product_service.dto.request.CreateProductRequest;
import com.digitalasset.product_service.dto.request.UpdateProductRequest;
import com.digitalasset.product_service.dto.response.*;
import com.digitalasset.product_service.entity.*;
import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.exception.ErrorCode;
import com.digitalasset.product_service.repository.CategoryRepository;
import com.digitalasset.product_service.repository.FileRepository;
import com.digitalasset.product_service.repository.ProductRepository;
import com.digitalasset.product_service.repository.ReviewLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ReviewLogRepository reviewLogRepository;
    private final PaymentServiceClient paymentServiceClient;
    private final MinioService minioService;
    private final FileRepository fileRepository;
    private final UserServiceClient userServiceClient;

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

                // Xóa file mới (có storageBucket và objectKey)
                if (file.getStorageBucket() != null && file.getObjectKey() != null) {
                    try {
                        minioService.deleteObjectFromBucket(file.getStorageBucket(), file.getObjectKey());
                        log.info("Deleted file from bucket: {}, key: {}", file.getStorageBucket(), file.getObjectKey());
                    } catch (Exception e) {
                        log.error("Failed to delete file from MinIO: bucket={}, key={}",
                                file.getStorageBucket(), file.getObjectKey(), e);
                    }
                }

                // Xóa file cũ (legacy - không có storageBucket)
                // Cần xác định bucket mặc định cho file cũ
                if (file.getStoredFilename() != null && file.getStorageBucket() == null) {
                    try {
                        // Với file cũ, mặc định là dùng bucket mặc định (digital-assets)
                        // Bạn cần xác định xem file cũ nằm ở bucket nào
                        String defaultBucket = "digital-assets";  // Hoặc bucket mặc định của bạn

                        minioService.deleteObjectFromBucket(defaultBucket, file.getStoredFilename());
                        log.info("Deleted legacy file from bucket: {}, key: {}", defaultBucket, file.getStoredFilename());

                        // Xóa các file liên quan (watermark, resized)
                        String baseName = file.getStoredFilename().replace("original_", "");
                        minioService.deleteObjectFromBucket(defaultBucket, "watermark_" + baseName);
                        minioService.deleteObjectFromBucket(defaultBucket, "resized_" + baseName);

                    } catch (Exception e) {
                        log.error("Failed to delete legacy file from MinIO: filename={}", file.getStoredFilename(), e);
                    }
                }
            }
        }

        productRepository.delete(existingProduct);
        log.info("Deleted product: {}", id);
    }

    @Override
    @Transactional(readOnly = true)
    public OwnershipResponse checkOwnership(String userId, UUID productId) {
        boolean owned = paymentServiceClient.checkOwnership(productId, userId);
        return new OwnershipResponse(owned);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasUserPurchasedProduct(UUID productId, String userId) {
        try {
            Boolean owned = paymentServiceClient.checkOwnership(productId, userId);
            log.debug("User {} owns product {}: {}", userId, productId, owned);
            return Boolean.TRUE.equals(owned);
        } catch (Exception e) {
            log.error("Failed to check purchase status for user {} product {}", userId, productId, e);
            return false;
        }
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
        product.setRejectionReason(reason);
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

    @Override
    @Transactional(readOnly = true)
    public Page<Product> getPopularProducts(Pageable pageable) {
        log.info("Getting popular products");

        try {
            // 1. Gọi sang payment service để lấy danh sách productId bán chạy
            var response = paymentServiceClient.getTopSellingProducts(pageable.getPageSize());

            if (response.getCode() != 200 || response.getResult() == null || response.getResult().isEmpty()) {
                log.warn("Failed to get top selling products, falling back to default");
                return getDefaultProducts(pageable);
            }

            List<TopProductResponse> topProducts = response.getResult();

            // 2. Lấy thông tin chi tiết của từng product
            List<UUID> productIds = topProducts.stream()
                    .map(TopProductResponse::getProductId)
                    .collect(Collectors.toList());

            List<Product> products = productRepository.findAllById(productIds).stream()
                    .filter(p -> p.getStatus() == ProductStatus.APPROVED)   
                    .collect(Collectors.toList());

            // 3. Sắp xếp theo thứ tự của topProducts
            Map<UUID, Product> productMap = products.stream()
                    .collect(Collectors.toMap(Product::getId, p -> p));

            List<Product> sortedProducts = productIds.stream()
                    .map(productMap::get)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            return new PageImpl<>(sortedProducts, pageable, sortedProducts.size());

        } catch (Exception e) {
            log.error("Error getting popular products", e);
            return getDefaultProducts(pageable);
        }
    }

    private Page<Product> getDefaultProducts(Pageable pageable) {
        // Fallback: lấy sản phẩm mới nhất
        return productRepository.findByStatus(ProductStatus.APPROVED, pageable);
    }

    @Override
    public AdminProductDetailResponse getAdminProductDetail(UUID productId) {
        Product product = getProductById(productId);

        // Lấy preview files
        List<FileResponse> previewFiles = fileRepository.findByProductIdAndFileTypeAndStatus(productId, "PREVIEW", FileStatus.ACTIVE)
                .stream().map(FileResponse::fromEntity).collect(Collectors.toList());

        // Lấy source files
        List<FileResponse> sourceFiles = fileRepository.findByProductIdAndFileTypeAndStatus(productId, "SOURCE", FileStatus.ACTIVE)
                .stream().map(FileResponse::fromEntity).collect(Collectors.toList());

        // Lấy thông tin seller
        String sellerName = null, sellerEmail = null;
        try {
            ApiResponse<UserInfoResponse> userResp = userServiceClient.getUserInfo(product.getSellerId());
            if (userResp != null && userResp.getCode() == 200 && userResp.getResult() != null) {
                sellerName = userResp.getResult().getFirstName() + " " + userResp.getResult().getLastName();
                sellerEmail = userResp.getResult().getEmail();
            }
        } catch (Exception e) {
            log.warn("Cannot fetch seller info for userId: {}", product.getSellerId(), e);
        }

        return AdminProductDetailResponse.builder()
                .id(product.getId())
                .sellerId(product.getSellerId())
                .sellerName(sellerName)
                .sellerEmail(sellerEmail)
                .title(product.getTitle())
                .description(product.getDescription())
                .price(product.getPrice())
                .demoUrl(product.getDemoUrl())
                .status(product.getStatus().name())
                .tags(product.getTags())
                .categoryId(product.getCategory() != null ? product.getCategory().getId() : null)
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .approvedAt(product.getApprovedAt())
                .approvedBy(product.getApprovedBy())
                .rejectionReason(product.getRejectionReason())
                .previewFiles(previewFiles)
                .sourceFiles(sourceFiles)
                .build();
    }

    @Override
    public Page<Product> getProductsByStatus(ProductStatus status, String search, UUID categoryId, Pageable pageable) {
        if (search != null && !search.isBlank() && categoryId != null) {
            return productRepository.findByStatusAndTitleContainingIgnoreCaseAndCategoryId(status, search, categoryId, pageable);
        } else if (search != null && !search.isBlank()) {
            return productRepository.findByStatusAndTitleContainingIgnoreCase(status, search, pageable);
        } else if (categoryId != null) {
            return productRepository.findByStatusAndCategoryId(status, categoryId, pageable);
        } else {
            return productRepository.findByStatus(status, pageable);
        }
    }

    @Override
    @Transactional
    public void deleteProductByAdmin(UUID productId) {
        Product product = getProductById(productId);
        product.setStatus(ProductStatus.DELETED);
        productRepository.save(product);
    }

    @Override
    public Page<AdminProductListResponse> getAdminProducts(ProductStatus status, String search, UUID categoryId, Pageable pageable) {
        // 1. Lấy page sản phẩm (entity)
        Page<Product> productPage = getProductsByStatus(status, search, categoryId, pageable);

        // 2. Thu thập tất cả sellerId duy nhất trong page hiện tại
        Set<UUID> sellerIds = productPage.getContent().stream()
                .map(Product::getSellerId)
                .collect(Collectors.toSet());

        // 3. Gọi user-service để lấy thông tin user (dùng cache)
        Map<UUID, UserInfoResponse> userInfoMap = new ConcurrentHashMap<>();
        for (UUID sellerId : sellerIds) {
            try {
                ApiResponse<UserInfoResponse> response = userServiceClient.getUserInfo(sellerId);
                if (response != null && response.getCode() == 200 && response.getResult() != null) {
                    userInfoMap.put(sellerId, response.getResult());
                }
            } catch (Exception e) {
                log.warn("Cannot fetch user info for sellerId: {}", sellerId, e);
            }
        }

        // 4. Map sang AdminProductListResponse
        List<AdminProductListResponse> responseList = productPage.getContent().stream()
                .map(product -> {
                    UserInfoResponse user = userInfoMap.get(product.getSellerId());
                    String sellerName = (user != null)
                            ? (user.getFirstName() + " " + user.getLastName()).trim()
                            : "Unknown Seller";
                    String sellerEmail = (user != null) ? user.getEmail() : "";

                    return AdminProductListResponse.builder()
                            .id(product.getId())
                            .sellerId(product.getSellerId())
                            .sellerName(sellerName)
                            .sellerEmail(sellerEmail)
                            .title(product.getTitle())
                            .description(product.getDescription())
                            .price(product.getPrice())
                            .demoUrl(product.getDemoUrl())
                            .status(product.getStatus().name())
                            .tags(product.getTags())
                            .createdAt(product.getCreatedAt())
                            .updatedAt(product.getUpdatedAt())
                            .approvedAt(product.getApprovedAt())
                            .build();
                })
                .collect(Collectors.toList());

        return new PageImpl<>(responseList, pageable, productPage.getTotalElements());
    }
}

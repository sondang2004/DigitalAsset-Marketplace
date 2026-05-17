package com.digitalasset.product_service.service;

import com.digitalasset.product_service.dto.request.CreateProductRequest;
import com.digitalasset.product_service.dto.request.ProductSearchRequest;
import com.digitalasset.product_service.dto.request.UpdateProductRequest;
import com.digitalasset.product_service.dto.response.AdminProductDetailResponse;
import com.digitalasset.product_service.dto.response.AdminProductListResponse;
import com.digitalasset.product_service.dto.response.OwnershipResponse;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface ProductService {
    Page<Product> listProducts(String title, Pageable pageable);
    Product getProductById(UUID id);
    Product createProduct(CreateProductRequest request, UUID sellerId);
    Product updateProduct(UUID id, UUID sellerId, UpdateProductRequest request);
    void deleteProduct(UUID id, UUID sellerId);

    OwnershipResponse checkOwnership(String userId, UUID productId);
    // Public advanced search
    boolean hasUserPurchasedProduct(UUID productId, String userId);

    Page<Product> searchProducts(ProductSearchRequest searchRequest, Pageable pageable);

    Page<Product> getPopularProducts(Pageable pageable);

    // Admin methods
    Page<Product> getPendingProducts(Pageable pageable);
    Product approveProduct(UUID productId, UUID adminId);
    Product rejectProduct(UUID productId, UUID adminId, String reason);

    AdminProductDetailResponse getAdminProductDetail(UUID productId);

    Page<Product> getProductsByStatus(ProductStatus status, String search, UUID categoryId, Pageable pageable);
    void deleteProductByAdmin(UUID productId);

    Page<AdminProductListResponse> getAdminProducts(ProductStatus status, String search, UUID categoryId, Pageable pageable);
}

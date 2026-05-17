package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.request.RejectProductRequest;
import com.digitalasset.product_service.dto.response.AdminProductDetailResponse;
import com.digitalasset.product_service.dto.response.AdminProductListResponse;
import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.ProductResponse;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import jakarta.validation.Valid;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/products")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Product API", description = "Admin operations for product review")
public class AdminProductController {

    private final ProductService productService;

    @GetMapping("/pending")
    @Operation(summary = "List all pending products for review")
    public ResponseEntity<ApiResponse<Page<ProductResponse>>> getPendingProducts(
                    @RequestParam(defaultValue = "0") int page,
                    @RequestParam(defaultValue = "10") int size) {

            Pageable pageable = PageRequest.of(page, size);
            Page<ProductResponse> responsePage = productService.getPendingProducts(pageable)
                            .map(ProductResponse::fromEntity);

            return ResponseEntity.ok(ApiResponse.<Page<ProductResponse>>builder()
                            .code(HttpStatus.OK.value())
                            .message("Success")
                            .result(responsePage)
                            .build());
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a pending product")
    public ResponseEntity<ApiResponse<ProductResponse>> approveProduct(
                    @PathVariable UUID id,
                    @AuthenticationPrincipal Jwt jwt) {
            UUID adminId = UUID.fromString(jwt.getSubject());
            Product approvedProduct = productService.approveProduct(id, adminId);
            return ResponseEntity.ok(ApiResponse.<ProductResponse>builder()
                            .code(HttpStatus.OK.value())
                            .message("Product approved successfully")
                            .result(ProductResponse.fromEntity(approvedProduct))
                            .build());
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a pending product")
    public ResponseEntity<ApiResponse<ProductResponse>> rejectProduct(
                    @PathVariable UUID id,
                    @Valid @RequestBody RejectProductRequest request,
                    @AuthenticationPrincipal Jwt jwt) {
            UUID adminId = UUID.fromString(jwt.getSubject());
            Product rejectedProduct = productService.rejectProduct(id, adminId, request.getReason());
            return ResponseEntity.ok(ApiResponse.<ProductResponse>builder()
                            .code(HttpStatus.OK.value())
                            .message("Product rejected successfully")
                            .result(ProductResponse.fromEntity(rejectedProduct))
                            .build());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get product details for admin")
    public ResponseEntity<ApiResponse<AdminProductDetailResponse>> getAdminProductDetail(@PathVariable UUID id) {
        AdminProductDetailResponse detail = productService.getAdminProductDetail(id);
        return ResponseEntity.ok(ApiResponse.success(detail));
    }
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<AdminProductListResponse>>> getAllProducts(
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        ProductStatus filterStatus = status != null ? status : ProductStatus.PENDING;
        Sort sort = Sort.by(Sort.Direction.fromString(sortDir), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<Product> productPage = productService.getProductsByStatus(filterStatus, search, categoryId, pageable);
        Page<AdminProductListResponse> responsePage = productService.getAdminProducts(filterStatus, search, categoryId, pageable);
        return ResponseEntity.ok(ApiResponse.success(responsePage));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteProduct(@PathVariable UUID id) {
        productService.deleteProductByAdmin(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}

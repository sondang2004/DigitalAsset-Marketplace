package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.request.CreateProductRequest;
import com.digitalasset.product_service.dto.request.UpdateProductRequest;
import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.ProductResponse;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.repository.ProductRepository;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/seller/products")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('SELLER')")
@Tag(name = "Seller Product API", description = "Operations for sellers to manage their own products")
public class ProductController {

        private final ProductService productService;
        private final ProductRepository productRepository;

        @GetMapping
        @Operation(summary = "List seller's own products")
        public ResponseEntity<ApiResponse<Page<ProductResponse>>> listMyProducts(
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "10") int size,
                        @RequestParam(defaultValue = "createdAt") String sortBy,
                        @RequestParam(defaultValue = "desc") String sortDir,
                        @AuthenticationPrincipal Jwt jwt) {

                UUID sellerId = UUID.fromString(jwt.getSubject());

                Sort.Direction direction = sortDir.equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
                Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

                Page<ProductResponse> responsePage = productRepository.findBySellerId(sellerId, pageable)
                                .map(ProductResponse::fromEntity);

                return ResponseEntity.ok(ApiResponse.<Page<ProductResponse>>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(responsePage)
                                .build());
        }

        @GetMapping("/{id}")
        @Operation(summary = "Get a product by ID")
        public ResponseEntity<ApiResponse<ProductResponse>> getProductDetail(@PathVariable UUID id) {
                return ResponseEntity.ok(ApiResponse.<ProductResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(ProductResponse.fromEntity(productService.getProductById(id)))
                                .build());
        }

        @PostMapping
        @Operation(summary = "Create a new product")
        public ResponseEntity<ApiResponse<ProductResponse>> createProduct(
                        @RequestBody CreateProductRequest request,
                        @AuthenticationPrincipal Jwt jwt) {
                UUID sellerId = UUID.fromString(jwt.getSubject());
                Product savedProduct = productService.createProduct(request, sellerId);
                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.<ProductResponse>builder()
                                .code(HttpStatus.CREATED.value())
                                .message("Product created successfully")
                                .result(ProductResponse.fromEntity(savedProduct))
                                .build());
        }

        @PutMapping("/{id}")
        @Operation(summary = "Update an existing product")
        public ResponseEntity<ApiResponse<ProductResponse>> updateProduct(
                        @PathVariable UUID id,
                        @RequestBody UpdateProductRequest request,
                        @AuthenticationPrincipal Jwt jwt) {
                UUID sellerId = UUID.fromString(jwt.getSubject());
                Product updatedProduct = productService.updateProduct(id, sellerId, request);
                return ResponseEntity.ok(ApiResponse.<ProductResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Product updated successfully")
                                .result(ProductResponse.fromEntity(updatedProduct))
                                .build());
        }

        @DeleteMapping("/{id}")
        @Operation(summary = "Delete a product")
        public ResponseEntity<ApiResponse<Void>> deleteProduct(
                        @PathVariable UUID id,
                        @AuthenticationPrincipal Jwt jwt) {
                UUID sellerId = UUID.fromString(jwt.getSubject());
                productService.deleteProduct(id, sellerId);
                return ResponseEntity.ok(ApiResponse.<Void>builder()
                                .code(HttpStatus.OK.value())
                                .message("Product deleted successfully")
                                .build());
        }
}

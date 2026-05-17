package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.request.ProductSearchRequest;
import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.dto.response.OwnershipResponse;
import com.digitalasset.product_service.dto.response.ProductResponse;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/public/products")
@RequiredArgsConstructor
@Tag(name = "Public Product API", description = "Public operations for browsing and searching products")
public class PublicProductController {

        private final ProductService productService;

        @GetMapping
        @Operation(summary = "Search and filter approved products")
        public ResponseEntity<ApiResponse<Page<ProductResponse>>> searchProducts(
                        @RequestParam(required = false) String query,
                        @RequestParam(required = false) UUID categoryId,
                        @RequestParam(required = false) BigDecimal minPrice,
                        @RequestParam(required = false) BigDecimal maxPrice,
                        @RequestParam(required = false) List<String> tags,
                        @RequestParam(required = false) UUID sellerId,
                        @RequestParam(required = false) Integer withinDays,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "20") int size,
                        @RequestParam(defaultValue = "createdAt") String sortBy,
                        @RequestParam(defaultValue = "desc") String sortDir) {

                ProductSearchRequest searchRequest = ProductSearchRequest.builder()
                                .query(query)
                                .categoryId(categoryId)
                                .minPrice(minPrice)
                                .maxPrice(maxPrice)
                                .tags(tags)
                                .sellerId(sellerId)
                                .status(ProductStatus.APPROVED) // Force public search to only see APPROVED products
                                .withinDays(withinDays)
                                .build();

                Sort.Direction direction = sortDir.equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
                Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

                Page<ProductResponse> responsePage = productService.searchProducts(searchRequest, pageable)
                                .map(ProductResponse::fromEntity);

                return ResponseEntity.ok(ApiResponse.<Page<ProductResponse>>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(responsePage)
                                .build());
        }

        @GetMapping("/popular")
        @Operation(summary = "Get popular products (best selling)")
        public ResponseEntity<ApiResponse<Page<ProductResponse>>> getPopularProducts(
                @RequestParam(defaultValue = "0") int page,
                @RequestParam(defaultValue = "10") int size) {

            try {
                Pageable pageable = PageRequest.of(
                        page,
                        size);

                Page<ProductResponse> response = productService
                        .getPopularProducts(pageable)
                        .map(ProductResponse::fromEntity);

                return ResponseEntity.ok(
                        ApiResponse.<Page<ProductResponse>>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(response)
                                .build()
                );

            } catch (Exception e) {
                log.error("Error getting popular products", e);

                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(
                                ApiResponse.<Page<ProductResponse>>builder()
                                        .code(HttpStatus.INTERNAL_SERVER_ERROR.value())
                                        .message("Failed to fetch popular products")
                                        .build()
                        );
            }
        }

        @GetMapping("/{id}")
        @Operation(summary = "Get an approved product by ID")
        public ResponseEntity<ApiResponse<ProductResponse>> getProductDetail(@PathVariable UUID id) {
                Product product = productService.getProductById(id);

                if (product.getStatus() != ProductStatus.APPROVED) {
                        // Depending on design, might return 404 or 403. Returning 404 is standard for
                        // hidden items.
                        return ResponseEntity.notFound().build();
                }

                return ResponseEntity.ok(ApiResponse.<ProductResponse>builder()
                                .code(HttpStatus.OK.value())
                                .message("Success")
                                .result(ProductResponse.fromEntity(product))
                                .build());
        }

        @GetMapping("/{id}/ownership")
        @Operation(summary = "Check if user owns the product")
        public OwnershipResponse checkOwnership(
                @AuthenticationPrincipal Jwt jwt,
                @PathVariable UUID id
        ) {
            if (jwt == null) {
                return new OwnershipResponse(false);
            }
            String userId = jwt.getSubject();
            return productService.checkOwnership(userId, id);
        }
}

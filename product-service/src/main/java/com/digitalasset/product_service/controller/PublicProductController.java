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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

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
                                .status(ProductStatus.APPROVED) // Force public search to only see APPROVED products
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
                        @PathVariable UUID id,
                        @RequestParam String userId) {
                return productService.checkOwnership(id, userId);
        }
}

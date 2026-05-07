package com.digitalasset.product_service.dto.response;

import com.digitalasset.product_service.entity.FileSecurityStatus;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {
    private UUID id;
    private UUID sellerId;
    private UUID categoryId;
    private String title;
    private String description;
    private BigDecimal price;
    private String demoUrl;
    private ProductStatus status;
    private Set<String> tags;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime approvedAt;
    private String previewImageUrl;

    public static ProductResponse fromEntity(Product product) {
        if (product == null) {
            return null;
        }
        String previewUrl = null;
        if (product.getFiles() != null) {
            previewUrl = product.getFiles().stream()
                    .filter(f -> "PREVIEW".equalsIgnoreCase(f.getFileType())
                            && FileSecurityStatus.CLEAN.name().equals(f.getSecurityStatus())
                            && f.getStatus() == FileStatus.ACTIVE)
                    .findFirst()
                    .map(f -> {
                        // Ưu tiên watermarkUrl -> resizedUrl -> originalFileUrl
                        if (f.getWatermarkUrl() != null && !f.getWatermarkUrl().isEmpty())
                            return f.getWatermarkUrl();
                        if (f.getResizedUrl() != null && !f.getResizedUrl().isEmpty())
                            return f.getResizedUrl();
                        return f.getOriginalFileUrl();
                    })
                    .orElse(null);
        }

        return ProductResponse.builder()
                .id(product.getId())
                .sellerId(product.getSellerId())
                .categoryId(product.getCategory() != null ? product.getCategory().getId() : null)
                .title(product.getTitle())
                .description(product.getDescription())
                .price(product.getPrice())
                .demoUrl(product.getDemoUrl())
                .status(product.getStatus())
                .tags(product.getTags())
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .approvedAt(product.getApprovedAt())
                .previewImageUrl(previewUrl)
                .build();
    }
}

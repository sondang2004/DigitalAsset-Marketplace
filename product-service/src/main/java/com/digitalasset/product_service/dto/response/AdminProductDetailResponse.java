package com.digitalasset.product_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Data
@Builder
public class AdminProductDetailResponse {
    private UUID id;
    private UUID sellerId;
    private String sellerName;
    private String sellerEmail;
    private String title;
    private String description;
    private BigDecimal price;
    private String demoUrl;
    private String status;
    private Set<String> tags;
    private UUID categoryId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime approvedAt;
    private UUID approvedBy;
    private String rejectionReason;
    private List<FileResponse> previewFiles;
    private List<FileResponse> sourceFiles;
}

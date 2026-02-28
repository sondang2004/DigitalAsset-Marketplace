package com.digitalasset.product_service.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductSearchRequest {
    private String query; // fuzzy search on title/description
    private UUID categoryId;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private List<String> tags;
    private String status; // defaults to APPROVED for public search
}

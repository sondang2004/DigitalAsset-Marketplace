package com.digitalasset.cart_service.dto.response;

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
public class CartItemDto {
    private UUID productId;
    private String productName;
    private String productImageUrl;
    private UUID sellerId;
    private BigDecimal currentPrice;
    private BigDecimal addedPrice;
    private int quantity;
    private boolean isSelected;
    private List<String> warnings;
}

package com.digitalasset.payment_service.dto.external;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CartItemDto {
    private UUID productId;
    private UUID sellerId;

    @JsonProperty("currentPrice")
    private BigDecimal addedPrice;
    private Integer quantity;
    private Boolean isSelected;
}

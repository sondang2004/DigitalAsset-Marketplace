package com.digitalasset.payment_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class OrderItemResponse {
    private UUID productId;
    private UUID sellerId;
    private BigDecimal priceAtPurchase;
}

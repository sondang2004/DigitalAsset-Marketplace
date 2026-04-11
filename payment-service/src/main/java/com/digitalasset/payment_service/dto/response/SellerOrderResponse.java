package com.digitalasset.payment_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SellerOrderResponse {
    private UUID orderId;
    private UUID productId;
    private String productTitle;
    private String buyerName;
    private String buyerEmail;
    private BigDecimal priceAtPurchase;
    private BigDecimal platformFee;
    private BigDecimal netAmount;
    private String status;
    private LocalDateTime createdAt;
    private String paymentMethod;
}

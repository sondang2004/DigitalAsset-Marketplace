package com.digitalasset.payment_service.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class AdminOrderResponse {
    private UUID id;
    private String userId;
    private String userEmail;
    private String userName;
    private BigDecimal totalAmount;
    private String status;
    private LocalDateTime createdAt;
    private List<OrderItemDetail> items;

    @Data
    @Builder
    public static class OrderItemDetail {
        private UUID productId;
        private String productName;
        private UUID sellerId;
        private BigDecimal priceAtPurchase;
        private Integer quantity;
    }
}

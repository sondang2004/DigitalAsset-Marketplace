package com.digitalasset.payment_service.dto.response;

import com.digitalasset.payment_service.domain.entity.LicenseKey;
import com.digitalasset.payment_service.domain.entity.OrderItem;
import com.digitalasset.payment_service.domain.enums.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderHistory {
    private UUID id;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private List<OrderItem> items;
    private List<LicenseKey> licenses;
    private Integer totalItems;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItem {
        private UUID productId;
        private UUID sellerId;
        private BigDecimal priceAtPurchase;
        private String productName;
    }
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LicenseKey {
        private UUID productId;
        private String keyString;
        private String productName;
        private BigDecimal priceAtPurchase;
    }
}

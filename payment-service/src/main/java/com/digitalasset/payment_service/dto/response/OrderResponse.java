package com.digitalasset.payment_service.dto.response;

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
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderResponse {
    private UUID id;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private BigDecimal subtotal;
    private BigDecimal platformFee;
    private BigDecimal discount;
    private LocalDateTime createdAt;
    private List<LicenseKeyDto> licenses;

    private List<OrderItemResponse>  orderItems;
}

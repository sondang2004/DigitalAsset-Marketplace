package com.digitalasset.cart_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutPayload {
    private String userId;
    private List<CartItemDto> items;
    private BigDecimal subtotal;
    private BigDecimal platformFee;
    private BigDecimal total;
}

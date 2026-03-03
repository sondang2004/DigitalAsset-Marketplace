package com.digitalasset.cart_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CartEstimateResponse {
    private BigDecimal subtotal;
    private BigDecimal shipping; // Not fully applicable for digital, but matching standard spec
    private BigDecimal tax;
    private BigDecimal platformFee;
    private BigDecimal discount;
    private BigDecimal total;
}

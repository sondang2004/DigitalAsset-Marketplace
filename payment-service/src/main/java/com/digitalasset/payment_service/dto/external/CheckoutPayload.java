package com.digitalasset.payment_service.dto.external;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutPayload {
    private List<CartItemDto> items;

    @JsonProperty("total")
    private BigDecimal totalAmount;
    private BigDecimal platformFee;
    private BigDecimal discount;
}

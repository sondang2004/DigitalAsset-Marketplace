package com.digitalasset.payment_service.dto.Projection;

import java.math.BigDecimal;

public interface OrderStatsProjection {
    Long getTotalOrders();
    BigDecimal getTotalSpent();
}

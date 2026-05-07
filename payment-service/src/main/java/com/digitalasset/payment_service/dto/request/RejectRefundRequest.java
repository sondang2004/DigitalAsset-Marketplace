package com.digitalasset.payment_service.dto.request;

import lombok.Data;

@Data
public class RejectRefundRequest {
    private String reason;
}

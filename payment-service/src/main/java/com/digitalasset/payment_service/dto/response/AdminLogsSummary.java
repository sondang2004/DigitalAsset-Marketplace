package com.digitalasset.payment_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AdminLogsSummary {
    private long totalLogsToday;
    private long suspiciousEvents;
    private long blockedActions;
    private long highRisk;
}

package com.digitalasset.payment_service.service;

import com.digitalasset.payment_service.client.InternalProductSettingsClient;
import com.digitalasset.payment_service.dto.response.PlatformSettingsResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
@Slf4j
public class PlatformFeeService {

    private final InternalProductSettingsClient internalProductSettingsClient;

    // Giá trị mặc định nếu không lấy được từ product-service (10%)
    private static final BigDecimal DEFAULT_COMMISSION_RATE = new BigDecimal("0.10");

    @Cacheable(value = "platformCommission", unless = "#result == null")
    public BigDecimal getCurrentCommissionRate() {
        try {
            PlatformSettingsResponse response = internalProductSettingsClient.getPlatformSettings();
            if (response != null && response.getCommission() != null) {
                Integer commissionPercent = response.getCommission();
                BigDecimal rate = BigDecimal.valueOf(commissionPercent)
                        .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
                log.info("Loaded platform commission: {}% (rate={})", commissionPercent, rate);
                return rate;
            }
        } catch (Exception e) {
            log.error("Failed to fetch platform settings from product-service, using default commission rate: {}",
                    DEFAULT_COMMISSION_RATE, e);
        }
        return DEFAULT_COMMISSION_RATE;
    }
}
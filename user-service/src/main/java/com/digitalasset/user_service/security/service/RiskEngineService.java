package com.digitalasset.user_service.security.service;

import com.digitalasset.user_service.security.entity.UserDevice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class RiskEngineService {

    /**
     * Evaluates action context against device history and increments risk.
     * In a real system, this integrates with GeoIP anomaly detection, 
     * frequency tracking, and behavioral models.
     */
    public double calculateDynamicRisk(UserDevice device, String ipAddress, String action) {
        double newRisk = device.getRiskScore();

        // Placeholder rules
        if ("DOWNLOAD".equalsIgnoreCase(action)) {
            newRisk += 0.05; // Base increment for sensitive action
        }
        
        if (device.getDeviceHash() == null || device.getDeviceHash().isBlank()) {
            newRisk += 0.5; // High risk for untracked requests
        }

        // Cap risk
        if (newRisk > 1.0) {
            newRisk = 1.0;
        }

        return newRisk;
    }
}

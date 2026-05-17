package com.digitalasset.user_service.service;

import com.digitalasset.user_service.entity.DeviceStatus;
import com.digitalasset.user_service.entity.UserDevice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class RiskEngineServiceTest {

    @InjectMocks
    private RiskEngineService riskEngineService;

    @Test
    void calculateDynamicRisk_WhenDownloadAction_ShouldIncrease0_05() {
        UserDevice device = UserDevice.builder().riskScore(0.5).deviceHash("hash").build();
        double newRisk = riskEngineService.calculateDynamicRisk(device, "1.1.1.1", "DOWNLOAD");
        assertThat(newRisk).isEqualTo(0.55);
    }

    @Test
    void calculateDynamicRisk_WhenUntrackedDevice_ShouldIncrease0_5() {
        UserDevice device = UserDevice.builder().riskScore(0.2).deviceHash(null).build();
        double newRisk = riskEngineService.calculateDynamicRisk(device, "1.1.1.1", "VIEW");
        assertThat(newRisk).isEqualTo(0.7);
    }

    @Test
    void calculateDynamicRisk_ShouldCapAt1_0() {
        UserDevice device = UserDevice.builder().riskScore(0.9).deviceHash(null).build();
        double newRisk = riskEngineService.calculateDynamicRisk(device, "1.1.1.1", "DOWNLOAD");
        assertThat(newRisk).isEqualTo(1.0); // 0.9 + 0.05 + 0.5 = 1.45 -> cap 1.0
    }
}
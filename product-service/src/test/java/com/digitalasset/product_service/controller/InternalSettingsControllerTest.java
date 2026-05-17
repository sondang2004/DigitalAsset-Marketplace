package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.PlatformSettingsResponse;
import com.digitalasset.product_service.service.PlatformSettingService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InternalSettingsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean protected RabbitTemplate rabbitTemplate;

    @MockitoBean
    private PlatformSettingService platformSettingService;

    @Test
    void getSettings_ShouldReturnOk() throws Exception {

        PlatformSettingsResponse response =
                PlatformSettingsResponse.builder()
                        .commission(15)
                        .maxUploadSize(1024)
                        .allowedTypes(List.of("image/png"))
                        .build();

        when(platformSettingService.getSettings())
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/internal/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commission").value(15));
    }
}
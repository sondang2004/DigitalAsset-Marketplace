package com.digitalasset.product_service.service;

import com.digitalasset.product_service.dto.request.PlatformSettingsRequest;
import com.digitalasset.product_service.dto.response.PlatformSettingsResponse;
import com.digitalasset.product_service.entity.PlatformSetting;
import com.digitalasset.product_service.repository.PlatformSettingRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlatformSettingServiceTest {

    @Mock private PlatformSettingRepository repository;
    @Mock private ObjectMapper objectMapper;
    @InjectMocks private PlatformSettingService platformSettingService;

    @BeforeEach
    void setUp() {
        // Optionally reset
    }

    @Test
    void getSettings_WithAllSettings_ReturnsMappedResponse() throws Exception {
        List<PlatformSetting> settings = Arrays.asList(
                PlatformSetting.builder().key("commission").value("15").build(),
                PlatformSetting.builder().key("max_upload_size").value("1024").build(),
                PlatformSetting.builder().key("allowed_types").value("[\"image/png\",\"image/jpeg\"]").build()
        );
        when(repository.findAll()).thenReturn(settings);
        when(objectMapper.readValue(eq("[\"image/png\",\"image/jpeg\"]"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(Arrays.asList("image/png", "image/jpeg"));

        PlatformSettingsResponse response = platformSettingService.getSettings();

        assertThat(response.getCommission()).isEqualTo(15);
        assertThat(response.getMaxUploadSize()).isEqualTo(1024);
        assertThat(response.getAllowedTypes()).containsExactly("image/png", "image/jpeg");
    }

    @Test
    void getSettings_WithMissingSettings_UsesDefaults() {
        when(repository.findAll()).thenReturn(List.of()); // empty

        PlatformSettingsResponse response = platformSettingService.getSettings();

        assertThat(response.getCommission()).isEqualTo(10);
        assertThat(response.getMaxUploadSize()).isEqualTo(500);
        assertThat(response.getAllowedTypes()).containsExactly("image/png", "image/jpeg", "video/mp4", "application/zip");
    }

    @Test
    void getSettings_WithCorruptedAllowedTypes_FallbackToDefault() throws Exception {
        List<PlatformSetting> settings = List.of(
                PlatformSetting.builder().key("allowed_types").value("invalid json").build()
        );
        when(repository.findAll()).thenReturn(settings);
        when(objectMapper.readValue(eq("invalid json"), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenThrow(new RuntimeException("parse error"));

        PlatformSettingsResponse response = platformSettingService.getSettings();

        assertThat(response.getAllowedTypes()).containsExactly("image/png", "image/jpeg", "video/mp4", "application/zip");
    }

    @Test
    void updateSettings_WithValidRequest_SavesOrUpdates() throws Exception {
        PlatformSettingsRequest request = new PlatformSettingsRequest();
        request.setCommission(20);
        request.setMaxUploadSize(200);
        request.setAllowedTypes(List.of("image/webp"));

        when(repository.findById("commission")).thenReturn(Optional.empty());
        when(repository.findById("max_upload_size")).thenReturn(Optional.empty());
        when(repository.findById("allowed_types")).thenReturn(Optional.empty());
        when(objectMapper.writeValueAsString(request.getAllowedTypes())).thenReturn("[\"image/webp\"]");

        platformSettingService.updateSettings(request);

        ArgumentCaptor<PlatformSetting> captor = ArgumentCaptor.forClass(PlatformSetting.class);
        verify(repository, times(3)).save(captor.capture());
        List<PlatformSetting> saved = captor.getAllValues();
        assertThat(saved).anyMatch(s -> s.getKey().equals("commission") && s.getValue().equals("20"));
        assertThat(saved).anyMatch(s -> s.getKey().equals("max_upload_size") && s.getValue().equals("200"));
        assertThat(saved).anyMatch(s -> s.getKey().equals("allowed_types") && s.getValue().equals("[\"image/webp\"]"));
    }

    @Test
    void updateSettings_WhenAllowedTypesSerializationFails_ThrowsException() throws Exception {
        PlatformSettingsRequest request = new PlatformSettingsRequest();
        request.setAllowedTypes(List.of("bad"));
        when(objectMapper.writeValueAsString(any())).thenThrow(new RuntimeException("serialization error"));

        assertThatThrownBy(() -> platformSettingService.updateSettings(request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Invalid allowed types format");
    }
}
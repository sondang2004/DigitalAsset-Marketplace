package com.digitalasset.product_service.service;

import com.digitalasset.product_service.dto.request.PlatformSettingsRequest;
import com.digitalasset.product_service.dto.response.PlatformSettingsResponse;
import com.digitalasset.product_service.entity.PlatformSetting;
import com.digitalasset.product_service.repository.PlatformSettingRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformSettingService {

    private final PlatformSettingRepository repository;
    private final ObjectMapper objectMapper;

    private static final String KEY_COMMISSION = "commission";
    private static final String KEY_MAX_UPLOAD_SIZE = "max_upload_size";
    private static final String KEY_ALLOWED_TYPES = "allowed_types";

    @Transactional(readOnly = true)
    public PlatformSettingsResponse getSettings() {
        Map<String, String> settings = repository.findAll().stream()
                .collect(Collectors.toMap(PlatformSetting::getKey, PlatformSetting::getValue));

        Integer commission = settings.containsKey(KEY_COMMISSION) ? Integer.parseInt(settings.get(KEY_COMMISSION)) : 10;
        Integer maxUploadSize = settings.containsKey(KEY_MAX_UPLOAD_SIZE) ? Integer.parseInt(settings.get(KEY_MAX_UPLOAD_SIZE)) : 500;
        List<String> allowedTypes;
        if (settings.containsKey(KEY_ALLOWED_TYPES)) {
            try {
                allowedTypes = objectMapper.readValue(settings.get(KEY_ALLOWED_TYPES), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                allowedTypes = Arrays.asList("image/png", "image/jpeg", "video/mp4", "application/zip");
            }
        } else {
            allowedTypes = Arrays.asList("image/png", "image/jpeg", "video/mp4", "application/zip");
        }

        return PlatformSettingsResponse.builder()
                .commission(commission)
                .maxUploadSize(maxUploadSize)
                .allowedTypes(allowedTypes)
                .build();
    }

    @Transactional
    public void updateSettings(PlatformSettingsRequest request) {
        if (request.getCommission() != null) {
            saveOrUpdate(KEY_COMMISSION, String.valueOf(request.getCommission()), "Platform fee percentage");
        }
        if (request.getMaxUploadSize() != null) {
            saveOrUpdate(KEY_MAX_UPLOAD_SIZE, String.valueOf(request.getMaxUploadSize()), "Max upload size in MB");
        }
        if (request.getAllowedTypes() != null && !request.getAllowedTypes().isEmpty()) {
            try {
                String json = objectMapper.writeValueAsString(request.getAllowedTypes());
                saveOrUpdate(KEY_ALLOWED_TYPES, json, "Allowed MIME types for upload");
            } catch (Exception e) {
                log.error("Failed to serialize allowed types", e);
                throw new RuntimeException("Invalid allowed types format");
            }
        }
    }

    private void saveOrUpdate(String key, String value, String description) {
        PlatformSetting setting = repository.findById(key).orElse(PlatformSetting.builder().key(key).build());
        setting.setValue(value);
        setting.setDescription(description);
        repository.save(setting);
    }
}
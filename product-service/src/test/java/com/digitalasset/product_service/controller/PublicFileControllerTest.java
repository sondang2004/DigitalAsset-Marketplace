package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.repository.FileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PublicFileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FileRepository fileRepository;

    private UUID productId;
    private FileEntity file;

    @BeforeEach
    void setUp() {
        productId = UUID.randomUUID();

        file = new FileEntity();
        file.setUuid(UUID.randomUUID());
        file.setOriginalFilename("preview.png");
        file.setSecurityStatus(FileSecurityStatus.CLEAN.name());
        file.setStatus(FileStatus.ACTIVE);
    }

    @Test
    void getPublicPreviewFiles_WithCleanFiles_ShouldReturnOk() throws Exception {

        when(fileRepository.findByProductIdAndFileTypeAndSecurityStatusAndStatus(
                any(),
                eq("PREVIEW"),
                eq("CLEAN"),
                eq(FileStatus.ACTIVE)
        )).thenReturn(List.of(file));

        mockMvc.perform(get("/api/v1/public/products/{id}/preview", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].originalFilename").value("preview.png"));
    }

    @Test
    void getPublicPreviewFiles_WithNoFiles_ShouldReturnEmptyList() throws Exception {

        when(fileRepository.findByProductIdAndFileTypeAndSecurityStatusAndStatus(
                any(),
                any(),
                any(),
                any()
        )).thenReturn(List.of());

        when(fileRepository.findByProductIdAndFileTypeAndStatus(
                any(),
                any(),
                any()
        )).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/public/products/{id}/preview", productId))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}
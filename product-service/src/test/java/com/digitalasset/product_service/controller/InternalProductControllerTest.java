package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.FileInfoDto;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.service.FileStorageService;
import com.digitalasset.product_service.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InternalProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean protected RabbitTemplate rabbitTemplate;

    @MockitoBean
    private FileStorageService fileStorageService;

    @Test
    void getProductStorageMetadata_ShouldReturnOk() throws Exception {

        UUID productId = UUID.randomUUID();

        Product product = new Product();
        product.setId(productId);
        product.setStatus(ProductStatus.APPROVED);

        FileEntity file = new FileEntity();
        file.setFileType("SOURCE");
        file.setStorageBucket("bucket");
        file.setObjectKey("object-key");
        file.setStatus(FileStatus.ACTIVE);

        product.setFiles(List.of(file));

        when(productService.getProductById(productId))
                .thenReturn(product);

        mockMvc.perform(get("/api/v1/internal/products/{id}/storage", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.storageBucket").value("bucket"))
                .andExpect(jsonPath("$.objectKey").value("object-key"));
    }

    @Test
    void getFileInfo_ShouldReturnOk() throws Exception {

        UUID fileId = UUID.randomUUID();

        Product product = new Product();
        product.setId(UUID.randomUUID());

        FileEntity file = new FileEntity();
        file.setProduct(product);
        file.setObjectKey("object-key");
        file.setStorageBucket("bucket");

        when(fileStorageService.getFile(fileId))
                .thenReturn(file);

        mockMvc.perform(get("/api/v1/internal/files/{id}/info", fileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.storageBucket").value("bucket"));
    }

    @Test
    void checkProductAccess_ShouldReturnTrue() throws Exception {

        UUID productId = UUID.randomUUID();

        when(productService.hasUserPurchasedProduct(productId, "user-1"))
                .thenReturn(true);

        mockMvc.perform(get("/api/v1/internal/products/{id}/access/{userId}",
                        productId,
                        "user-1"))
                .andExpect(status().isOk())
                .andExpect(content().string("true"));
    }
}
package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.DownloadUrlResponse;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import com.digitalasset.product_service.entity.FileStatus;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.service.FileStorageService;
import com.digitalasset.product_service.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private FileStorageService fileStorageService;

//    @MockitoBean protected RabbitTemplate rabbitTemplate;

    @Test
    void getSourceDownloadUrls_ShouldReturnOk() throws Exception {

        UUID productId = UUID.randomUUID();
        UUID fileId = UUID.randomUUID();

        Product product = new Product();

        FileEntity file = new FileEntity();
        file.setUuid(fileId);
        file.setOriginalFilename("demo.zip");
        file.setContentType("application/zip");
        file.setFileSize(1000L);
        file.setSecurityStatus(FileSecurityStatus.CLEAN.name());
        file.setStatus(FileStatus.ACTIVE);

        when(productService.getProductById(productId))
                .thenReturn(product);

        when(productService.hasUserPurchasedProduct(productId, "buyer-id"))
                .thenReturn(true);

        when(fileStorageService.getSourceFilesByProduct(productId))
                .thenReturn(List.of(file));

        when(fileStorageService.getSecureDownloadUrl(fileId, "buyer-id"))
                .thenReturn("http://download-url");

        mockMvc.perform(get("/api/v1/user/products/{id}/files/source", productId)
                        .with(jwt().jwt(Jwt.withTokenValue("token")
                                        .subject("buyer-id")
                                        .header("alg", "none")
                                        .build())
                                .authorities(() -> "ROLE_BUYER")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$[0].filename").value("demo.zip"));
    }
}
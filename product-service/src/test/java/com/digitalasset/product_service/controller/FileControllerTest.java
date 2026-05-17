package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.base.BaseControllerTest;
import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.service.FileStorageService;
import com.digitalasset.product_service.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class FileControllerTest extends BaseControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @MockitoBean
    private FileStorageService fileStorageService;

    @MockitoBean
    private ProductService productService;

    private JwtRequestPostProcessor sellerJwt() {
        return jwt().jwt(jwt -> jwt
                        .subject("seller-id")
                        .claim("realm_access.roles", List.of("SELLER"))
                )
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SELLER")));
    }

    private JwtRequestPostProcessor buyerJwt() {
        return jwt().jwt(jwt -> jwt
                        .subject("buyer-id")
                        .claim("realm_access.roles", List.of("BUYER"))
                )
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
    }

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void uploadFile_ShouldReturnOk() throws Exception {

        UUID productId = UUID.randomUUID();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.png",
                "image/png",
                "hello".getBytes()
        );

        FileEntity entity = new FileEntity();
        entity.setId(UUID.randomUUID());

        when(fileStorageService.uploadAndProcessFile(any(), any(), any()))
                .thenReturn(entity);

        mockMvc.perform(
                        MockMvcRequestBuilders.multipart(
                                        "/api/v1/seller/products/{productId}/files",
                                        productId
                                )
                                .file(file)
                                .param("fileType", "PREVIEW")
                                .with(sellerJwt())
                )
                .andExpect(status().isOk());
    }

    @Test
    void getProductFiles_ShouldReturnOk() throws Exception {

        UUID productId = UUID.randomUUID();

        FileEntity entity = new FileEntity();
        entity.setId(UUID.randomUUID());

        when(fileStorageService.getFilesByProduct(productId))
                .thenReturn(List.of(entity));

        mockMvc.perform(
                        MockMvcRequestBuilders.get(
                                        "/api/v1/seller/products/{productId}/files",
                                        productId
                                )
                                .with(sellerJwt())
                )
                .andExpect(status().isOk());
    }

    @Test
    void getDownloadUrl_AsBuyerWithoutPurchase_ShouldReturnForbidden() throws Exception {

        UUID fileId = UUID.randomUUID();

        Product product = new Product();
        product.setId(UUID.randomUUID());

        FileEntity file = new FileEntity();
        file.setProduct(product);

        when(fileStorageService.getFile(fileId))
                .thenReturn(file);

        when(productService.hasUserPurchasedProduct(any(), any()))
                .thenReturn(false);

        mockMvc.perform(
                        MockMvcRequestBuilders.get(
                                        "/api/v1/seller/products/files/{uuid}/download",
                                        fileId
                                )
                                .with(buyerJwt())
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void getDownloadUrl_AsBuyerWithPurchase_ShouldReturnOk() throws Exception {

        UUID fileId = UUID.randomUUID();

        Product product = new Product();
        product.setId(UUID.randomUUID());

        FileEntity file = new FileEntity();
        file.setProduct(product);

        when(fileStorageService.getFile(fileId))
                .thenReturn(file);

        when(productService.hasUserPurchasedProduct(any(), any()))
                .thenReturn(true);

        when(fileStorageService.getSecureDownloadUrl(any(), any()))
                .thenReturn("https://download-url");

        mockMvc.perform(
                        MockMvcRequestBuilders.get(
                                        "/api/v1/seller/products/files/{uuid}/download",
                                        fileId
                                )
                                .with(buyerJwt())
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result")
                        .value("https://download-url"));
    }
}
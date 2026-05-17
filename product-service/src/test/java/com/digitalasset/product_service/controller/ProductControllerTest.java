package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.request.CreateProductRequest;
import com.digitalasset.product_service.dto.request.UpdateProductRequest;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.repository.ProductRepository;
import com.digitalasset.product_service.service.ProductService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.*;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean protected RabbitTemplate rabbitTemplate;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private ProductRepository productRepository;

    private JwtRequestPostProcessor sellerJwt() {
        return jwt().jwt(jwt -> jwt
                .subject(UUID.randomUUID().toString())
                .claim("realm_access", Map.of("roles", List.of("SELLER")))
        ).authorities(List.of(new SimpleGrantedAuthority("ROLE_SELLER")));
    }

    private Product product() {
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setTitle("Test Product");
        product.setDescription("Description");
        product.setPrice(BigDecimal.valueOf(100));
        product.setStatus(ProductStatus.APPROVED);
        return product;
    }

    @Test
    void listMyProducts_ShouldReturnOk() throws Exception {

        Product product = product();

        Page<Product> page = new PageImpl<>(List.of(product));

        when(productRepository.findBySellerId(any(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/seller/products")
                        .with(sellerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Success"));
    }

    @Test
    void getProductDetail_ShouldReturnOk() throws Exception {

        Product product = product();

        when(productService.getProductById(product.getId()))
                .thenReturn(product);

        mockMvc.perform(get("/api/v1/seller/products/{id}", product.getId())
                        .with(sellerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.title").value("Test Product"));
    }

    @Test
    void createProduct_ShouldReturnCreated() throws Exception {

        Product product = product();

        CreateProductRequest request = new CreateProductRequest();
        request.setTitle("Test Product");

        when(productService.createProduct(any(), any()))
                .thenReturn(product);

        mockMvc.perform(post("/api/v1/seller/products")
                        .with(sellerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message")
                        .value("Product created successfully"));
    }

    @Test
    void updateProduct_ShouldReturnOk() throws Exception {

        Product product = product();

        UpdateProductRequest request = new UpdateProductRequest();
        request.setTitle("Updated Product");

        when(productService.updateProduct(any(), any(), any()))
                .thenReturn(product);

        mockMvc.perform(put("/api/v1/seller/products/{id}", product.getId())
                        .with(sellerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("Product updated successfully"));
    }

    @Test
    void deleteProduct_ShouldReturnOk() throws Exception {

        UUID productId = UUID.randomUUID();

        doNothing().when(productService)
                .deleteProduct(any(), any());

        mockMvc.perform(delete("/api/v1/seller/products/{id}", productId)
                        .with(sellerJwt()))
                .andExpect(status().isOk());

        verify(productService).deleteProduct(any(), any());
    }
}
package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.client.DownloadServiceClient;
import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.client.UserServiceClient;
import com.digitalasset.product_service.config.JwtDecoderConfiguration;
import com.digitalasset.product_service.dto.request.ProductSearchRequest;
import com.digitalasset.product_service.dto.response.OwnershipResponse;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.entity.ProductStatus;
import com.digitalasset.product_service.interceptor.RateLimitInterceptor;
import com.digitalasset.product_service.service.ProductService;
import io.minio.MinioClient;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class PublicProductControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private MinioClient minioClient;

    @MockitoBean
    private PaymentServiceClient  paymentServiceClient;

    @MockitoBean private UserServiceClient userServiceClient;
    @MockitoBean private DownloadServiceClient downloadServiceClient;
    @MockitoBean private JwtDecoderConfiguration jwtDecoderConfiguration;
    @MockitoBean private RateLimitInterceptor rateLimitInterceptor;
    @MockitoBean private RabbitListenerEndpointRegistry rabbitListenerEndpointRegistry;

    @Test
    void searchProducts_ShouldReturnPageOfProducts() throws Exception {
        UUID productId = UUID.randomUUID();
        Product product = Product.builder()
                .id(productId)
                .title("Test Product")
                .price(BigDecimal.valueOf(99.99))
                .status(ProductStatus.APPROVED)
                .build();
        Page<Product> productPage = new PageImpl<>(List.of(product));
        when(productService.searchProducts(any(ProductSearchRequest.class), any(Pageable.class)))
                .thenReturn(productPage);

        mockMvc.perform(get("/api/v1/public/products")
                        .param("query", "test")
                        .param("page", "0")
                        .param("size", "20")
                        .param("sortBy", "createdAt")
                        .param("sortDir", "desc"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.result.content[0].title").value("Test Product"));
    }

    @Test
    void searchProducts_WithAllFilters_ShouldReturnSuccess() throws Exception {
        UUID categoryId = UUID.randomUUID();
        UUID sellerId = UUID.randomUUID();
        Page<Product> emptyPage = Page.empty();
        when(productService.searchProducts(any(ProductSearchRequest.class), any(Pageable.class)))
                .thenReturn(emptyPage);

        mockMvc.perform(get("/api/v1/public/products")
                        .param("query", "phone")
                        .param("categoryId", categoryId.toString())
                        .param("minPrice", "10")
                        .param("maxPrice", "100")
                        .param("tags", "electronics", "new")
                        .param("sellerId", sellerId.toString())
                        .param("withinDays", "30")
                        .param("page", "2")
                        .param("size", "15")
                        .param("sortBy", "price")
                        .param("sortDir", "asc"))
                .andExpect(status().isOk());
    }

    @Test
    void getPopularProducts_Success() throws Exception {
        Product product = Product.builder()
                .id(UUID.randomUUID())
                .title("Popular Product")
                .price(BigDecimal.TEN)
                .status(ProductStatus.APPROVED)
                .build();
        Page<Product> productPage = new PageImpl<>(List.of(product));
        when(productService.getPopularProducts(any(Pageable.class))).thenReturn(productPage);

        mockMvc.perform(get("/api/v1/public/products/popular")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.content[0].title").value("Popular Product"));
    }

    @Test
    void getPopularProducts_WhenServiceThrowsException_ShouldReturnInternalServerError() throws Exception {
        when(productService.getPopularProducts(any(Pageable.class)))
                .thenThrow(new RuntimeException("Database error"));

        mockMvc.perform(get("/api/v1/public/products/popular"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message").value("Failed to fetch popular products"));
    }

    @Test
    void getProductDetail_WhenProductApproved_ShouldReturnProduct() throws Exception {
        UUID productId = UUID.randomUUID();
        Product product = Product.builder()
                .id(productId)
                .title("Approved Product")
                .status(ProductStatus.APPROVED)
                .build();
        when(productService.getProductById(productId)).thenReturn(product);

        mockMvc.perform(get("/api/v1/public/products/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.title").value("Approved Product"));
    }

    @Test
    void getProductDetail_WhenProductNotApproved_ShouldReturnNotFound() throws Exception {
        UUID productId = UUID.randomUUID();
        Product product = Product.builder()
                .id(productId)
                .status(ProductStatus.PENDING)
                .build();
        when(productService.getProductById(productId)).thenReturn(product);

        mockMvc.perform(get("/api/v1/public/products/{id}", productId))
                .andExpect(status().isNotFound());
    }

    @Test
    void checkOwnership_WithAuthenticatedUser_ShouldReturnOwnershipTrue() throws Exception {
        UUID productId = UUID.randomUUID();
        OwnershipResponse ownership = new OwnershipResponse(true);
        when(productService.checkOwnership(anyString(), eq(productId))).thenReturn(ownership);

        mockMvc.perform(get("/api/v1/public/products/{id}/ownership", productId)
                        .with(jwt().jwt(jwt -> jwt.claim("sub", "user123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owned").value(true));
    }

    @Test
    void checkOwnership_WithAuthenticatedUser_ShouldReturnOwnershipFalse() throws Exception {
        UUID productId = UUID.randomUUID();
        OwnershipResponse ownership = new OwnershipResponse(false);
        when(productService.checkOwnership(anyString(), eq(productId))).thenReturn(ownership);

        mockMvc.perform(get("/api/v1/public/products/{id}/ownership", productId)
                        .with(jwt().jwt(jwt -> jwt.claim("sub", "user123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owned").value(false));
    }

    @Test
    void checkOwnership_WithoutAuthentication_ShouldReturnFalse() throws Exception {
        UUID productId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/public/products/{id}/ownership", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owned").value(false));
    }
}
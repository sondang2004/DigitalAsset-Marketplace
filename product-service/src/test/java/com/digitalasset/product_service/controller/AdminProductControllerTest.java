package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.base.BaseControllerTest;
import com.digitalasset.product_service.dto.request.RejectProductRequest;
import com.digitalasset.product_service.dto.response.*;
import com.digitalasset.product_service.entity.Product;
import com.digitalasset.product_service.service.ProductService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// KHÔNG cần @SpringBootTest, @ActiveProfiles vì đã có trong BaseControllerTest
// KHÔNG cần các @MockitoBean vì BaseControllerTest đã có
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.listener.direct.auto-startup=false"
})
public class AdminProductControllerTest extends BaseControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean  // vẫn cần mock ProductService vì BaseControllerTest không mock nó
    private ProductService productService;

    private final UUID adminId = UUID.randomUUID();

    private JwtRequestPostProcessor adminJwt() {
        return jwt().jwt(jwt -> jwt
                .subject(adminId.toString())
                .claim("realm_access", Map.of("roles", List.of("ADMIN")))
        ).authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void getPendingProducts_shouldReturnPage() throws Exception {
        when(productService.getPendingProducts(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/v1/admin/products/pending")
                        .param("page", "0")
                        .param("size", "10")
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void approveProduct_shouldReturnOk() throws Exception {
        UUID productId = UUID.randomUUID();
        when(productService.approveProduct(eq(productId), any(UUID.class)))
                .thenReturn(Product.builder().id(productId).build());

        mockMvc.perform(post("/api/v1/admin/products/{id}/approve", productId)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Product approved successfully"));
    }

    @Test
    void rejectProduct_shouldReturnOk() throws Exception {
        UUID productId = UUID.randomUUID();
        RejectProductRequest request = new RejectProductRequest();
        request.setReason("This product is not good enough for our platform");
        when(productService.rejectProduct(eq(productId), any(UUID.class), anyString()))
                .thenReturn(Product.builder().id(productId).build());

        mockMvc.perform(post("/api/v1/admin/products/{id}/reject", productId)
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Product rejected successfully"));
    }

    @Test
    void getAdminProductDetail_shouldReturnDetail() throws Exception {
        UUID productId = UUID.randomUUID();
        AdminProductDetailResponse detail = AdminProductDetailResponse.builder().id(productId).build();
        when(productService.getAdminProductDetail(productId)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/admin/products/{id}", productId)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.id").value(productId.toString()));
    }

    @Test
    void getAllProducts_shouldReturnPage() throws Exception {
        Page<AdminProductListResponse> page = new PageImpl<>(List.of());
        when(productService.getAdminProducts(any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/admin/products")
                        .param("status", "PENDING")
                        .param("search", "test")
                        .param("page", "0")
                        .param("size", "10")
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void deleteProduct_shouldReturnOk() throws Exception {
        UUID productId = UUID.randomUUID();
        doNothing().when(productService).deleteProductByAdmin(productId);

        mockMvc.perform(delete("/api/v1/admin/products/{id}", productId)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Success"));
    }
    @Test
    @WithMockUser(roles = "BUYER")
    void accessWithoutAdminRole_shouldReturnForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/products/pending"))
                .andExpect(status().isForbidden());
    }
}
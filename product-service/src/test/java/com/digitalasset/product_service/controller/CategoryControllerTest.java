package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.base.BaseControllerTest;
import com.digitalasset.product_service.dto.request.CategoryRequest;
import com.digitalasset.product_service.dto.response.CategoryResponse;
import com.digitalasset.product_service.service.CategoryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class CategoryControllerTest extends BaseControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @MockitoBean
    private CategoryService categoryService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private JwtRequestPostProcessor adminJwt() {
        return jwt().jwt(jwt -> jwt
                        .subject("admin-id")
                        .claim("realm_access", Map.of("roles", List.of("ADMIN")))
                )
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    private JwtRequestPostProcessor buyerJwt() {
        return jwt().jwt(jwt -> jwt
                        .subject("buyer-id")
                        .claim("realm_access", Map.of("roles", List.of("BUYER")))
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
    void getAllCategories_ShouldReturnOk() throws Exception {

        CategoryResponse response = CategoryResponse.builder()
                .id(UUID.randomUUID())
                .name("3D")
                .build();

        when(categoryService.getAllCategories())
                .thenReturn(List.of(response));

        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].name").value("3D"));
    }

    @Test
    void getCategoryById_ShouldReturnOk() throws Exception {

        UUID id = UUID.randomUUID();

        CategoryResponse response = CategoryResponse.builder()
                .id(id)
                .name("Mockup")
                .build();

        when(categoryService.getCategoryById(id))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/categories/{id}", id)
                        .with(buyerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.name").value("Mockup"));
    }

    @Test
    void createCategory_ShouldReturnCreated() throws Exception {

        CategoryRequest request = new CategoryRequest();
        request.setName("UI Kit");

        CategoryResponse response = CategoryResponse.builder()
                .id(UUID.randomUUID())
                .name("UI Kit")
                .build();

        when(categoryService.createCategory(any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/categories")
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result.name").value("UI Kit"));
    }

    @Test
    void createCategory_WithoutAdmin_ShouldReturnForbidden() throws Exception {

        CategoryRequest request = new CategoryRequest();
        request.setName("UI Kit");

        mockMvc.perform(post("/api/v1/categories")
                        .with(buyerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateCategory_ShouldReturnOk() throws Exception {

        UUID id = UUID.randomUUID();

        CategoryRequest request = new CategoryRequest();
        request.setName("Updated");

        CategoryResponse response = CategoryResponse.builder()
                .id(id)
                .name("Updated")
                .build();

        when(categoryService.updateCategory(any(), any()))
                .thenReturn(response);

        mockMvc.perform(put("/api/v1/categories/{id}", id)
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.name").value("Updated"));
    }

    @Test
    void deleteCategory_ShouldReturnOk() throws Exception {

        UUID id = UUID.randomUUID();

        doNothing().when(categoryService).deleteCategory(id);

        mockMvc.perform(delete("/api/v1/categories/{id}", id)
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("Category deleted successfully"));
    }
}
package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.response.RecommendationResponse;
import com.digitalasset.product_service.service.RecommendationService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecommendationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RecommendationService recommendationService;

    @MockitoBean protected RabbitTemplate rabbitTemplate;

    @Test
    void getRecommendations_ShouldReturnOk() throws Exception {

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user1", null)
        );

        when(recommendationService.getRecommendations("user1", 10))
                .thenReturn(List.of(new RecommendationResponse()));

        mockMvc.perform(get("/api/v1/recommendations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void getPopularProducts_ShouldReturnOk() throws Exception {

        when(recommendationService.getPopularProducts(10))
                .thenReturn(List.of(new RecommendationResponse()));

        mockMvc.perform(get("/api/v1/recommendations/popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }
}
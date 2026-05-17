package com.digitalasset.product_service.controller;

import com.digitalasset.product_service.dto.request.CreateReviewRequest;
import com.digitalasset.product_service.dto.response.RatingSummaryResponse;
import com.digitalasset.product_service.entity.Review;
import com.digitalasset.product_service.service.ReviewService;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean protected RabbitTemplate rabbitTemplate;

    @MockitoBean
    private ReviewService reviewService;

    @Test
    void createReview_ShouldReturnOk() throws Exception {

        UUID productId = UUID.randomUUID();

        CreateReviewRequest request = new CreateReviewRequest();

        when(reviewService.createReview(any(), any(), any()))
                .thenReturn(new Review());

        mockMvc.perform(post("/api/v1/products/{id}/reviews", productId)
                        .with(jwt().jwt(Jwt.withTokenValue("token")
                                .subject("user1")
                                .header("alg", "none")
                                .build()))
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void getReviews_ShouldReturnOk() throws Exception {

        UUID productId = UUID.randomUUID();

        when(reviewService.getReviews(productId))
                .thenReturn(List.of(new Review()));

        mockMvc.perform(get("/api/v1/products/{id}/reviews", productId))
                .andExpect(status().isOk());
    }

    @Test
    void getRatingSummary_ShouldReturnOk() throws Exception {

        UUID productId = UUID.randomUUID();

        when(reviewService.getRatingSummary(productId))
                .thenReturn(new RatingSummaryResponse(4.5, 10));

        mockMvc.perform(get("/api/v1/products/{id}/rating", productId))
                .andExpect(status().isOk());
    }
}
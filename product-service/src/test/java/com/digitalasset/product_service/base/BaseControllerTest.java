package com.digitalasset.product_service.base;

import com.digitalasset.product_service.client.DownloadServiceClient;
import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.client.UserServiceClient;
import com.digitalasset.product_service.config.JwtDecoderConfiguration;
import com.digitalasset.product_service.config.TestSecurityConfig;
import com.digitalasset.product_service.exception.GlobalExceptionHandler;
import com.digitalasset.product_service.interceptor.RateLimitInterceptor;
import io.minio.MinioClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
@Import({TestSecurityConfig.class, GlobalExceptionHandler.class})
public abstract class BaseControllerTest {

    @MockitoBean protected RabbitTemplate rabbitTemplate;
    @MockitoBean protected MinioClient minioClient;
    @MockitoBean protected PaymentServiceClient paymentServiceClient;
    @MockitoBean protected UserServiceClient userServiceClient;
    @MockitoBean protected DownloadServiceClient downloadServiceClient;
    @MockitoBean protected JwtDecoder jwtDecoder;
    @MockitoBean protected JwtDecoderConfiguration jwtDecoderConfiguration;
    @MockitoBean protected RateLimitInterceptor rateLimitInterceptor;
}
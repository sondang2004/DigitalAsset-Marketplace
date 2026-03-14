package com.digitalasset.product_service;

import com.digitalasset.product_service.dto.*;
import com.digitalasset.product_service.entity.*;
import com.digitalasset.product_service.repository.*;
import com.digitalasset.product_service.service.*;
import com.digitalasset.product_service.dto.request.*;
import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.worker.ScanWorker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@SpringBootTest
@TestPropertySource(properties = {
                "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
                "spring.rabbitmq.host=localhost"
})
public class UploadPipelineE2EServiceTest {

        @Autowired
        private ProductService productService;

        @Autowired
        private FileStorageService fileStorageService;

        @Autowired
        private ScanWorker scanWorker;

        @Autowired
        private FileRepository fileRepository;

        @Autowired
        private ProductRepository productRepository;

        @Autowired
        private CategoryRepository categoryRepository;

        @MockitoBean
        private MinioService minioService;

        @MockitoBean
        private RabbitTemplate rabbitTemplate;

        @MockitoBean
        private FileScanService fileScanService;

        @MockitoBean
        private PaymentServiceClient paymentServiceClient;

        @MockitoBean
        private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

        private UUID sellerId = UUID.randomUUID();
        private UUID adminId = UUID.randomUUID();

        @Test
        public void simulateEndToEndUploadPipeline() throws Exception {
                // 0. Setup Category
                Category category = new Category();
                category.setName("Test Category");
                category = categoryRepository.save(category);

                // 1. Seller creates product
                CreateProductRequest createReq = new CreateProductRequest();
                createReq.setTitle("Test Digital Asset");
                createReq.setDescription("A high quality test image");
                createReq.setPrice(BigDecimal.valueOf(10.99));
                createReq.setCategoryId(category.getId());

                Product product = productService.createProduct(createReq, sellerId);
                assertNotNull(product.getId());
                assertEquals(ProductStatus.PENDING, product.getStatus());

                // 2. Seller uploads valid image
                byte[] imageBytes = java.util.Base64.getDecoder()
                                .decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=");
                MockMultipartFile mockFile = new MockMultipartFile(
                                "file", "test.png", "image/png", imageBytes);

                // Mock Minio presigned URL for the test verification
                when(minioService.getPresignedUrlFromBucket(anyString(), anyString()))
                                .thenReturn("http://localhost:9000/presigned-url");

                FileEntity uploadedFile = fileStorageService.uploadAndProcessFile(product.getId(), mockFile, "image");

                // 3. File enters quarantine bucket
                assertNotNull(uploadedFile.getUuid());
                assertEquals(FileStatus.ACTIVE, uploadedFile.getStatus());
                assertEquals(FileSecurityStatus.SCANNING.name(), uploadedFile.getSecurityStatus());
                assertEquals("digital-assets-quarantine", uploadedFile.getStorageBucket());
                assertTrue(uploadedFile.getObjectKey().contains("test.png"));

                // Verify MinIO object placement in quarantine
                verify(minioService).uploadStreamToBucket(
                                eq("digital-assets-quarantine"),
                                any(InputStream.class),
                                anyLong(),
                                eq("image/png"),
                                eq(uploadedFile.getObjectKey()));

                // Verify scan job execution published to RabbitMQ
                verify(rabbitTemplate).convertAndSend(
                                eq("digital-assets-exchange"),
                                eq("file.scan"),
                                any(FileScanJobMessage.class));

                // 4. Scan worker scans file
                // We simulate the worker picking it up by calling it synchronously
                // Mock ClamAV scan as passing by using doAnswer to mutate the entity
                doAnswer(invocation -> {
                        FileEntity entity = invocation.getArgument(1, FileEntity.class);
                        entity.setSecurityStatus(FileSecurityStatus.CLEAN.name());
                        return null;
                }).when(fileScanService).scanFile(any(File.class), any(FileEntity.class));

                // Mock minio stream for download
                when(minioService.downloadStreamFromBucket(eq("digital-assets-quarantine"), anyString()))
                                .thenAnswer(invocation -> new ByteArrayInputStream(imageBytes));

                FileScanJobMessage message = FileScanJobMessage.builder().fileUuid(uploadedFile.getUuid()).build();
                scanWorker.processScanJob(message);

                // 5. File moves to clean bucket
                FileEntity scannedFile = fileRepository.findByUuidAndStatus(uploadedFile.getUuid(), FileStatus.ACTIVE)
                                .orElseThrow();
                assertEquals(FileStatus.ACTIVE, scannedFile.getStatus());
                assertEquals(FileSecurityStatus.CLEAN.name(), scannedFile.getSecurityStatus());
                assertEquals("digital-assets-clean", scannedFile.getStorageBucket());

                // Verify MinIO placement moved to clean bucket
                verify(minioService).uploadStreamToBucket(
                                eq("digital-assets-clean"),
                                any(InputStream.class),
                                anyLong(),
                                eq("image/png"),
                                eq(scannedFile.getObjectKey()));
                verify(minioService).deleteObjectFromBucket("digital-assets-quarantine", uploadedFile.getObjectKey());

                // 6. Thumbnail is generated (via FileProcessingService in ScanWorker)
                // Verify thumbnail & watermark placement in MinIO
                // Because "test.png" is used and content type starts with "image/", it
                // generates thumbnails
                verify(minioService, atLeastOnce()).uploadStreamToBucket(
                                eq("digital-assets-preview"),
                                any(InputStream.class),
                                anyLong(),
                                eq("image/png"),
                                org.mockito.ArgumentMatchers.contains("resized_"));

                verify(minioService, atLeastOnce()).uploadStreamToBucket(
                                eq("digital-assets-preview"),
                                any(InputStream.class),
                                anyLong(),
                                eq("image/png"),
                                org.mockito.ArgumentMatchers.contains("watermark_"));

                // 7. Admin approves product
                Product approvedProduct = productService.approveProduct(product.getId(), adminId);
                assertEquals(ProductStatus.APPROVED, approvedProduct.getStatus());

                // 8. Presigned download URL works
                String downloadUrl = fileStorageService.getSecureDownloadUrl(scannedFile.getUuid());

                // Verify we got a URL from MinIO clean-bucket
                verify(minioService, atLeastOnce()).getPresignedUrlFromBucket("digital-assets-clean", scannedFile.getObjectKey());
                assertNotNull(downloadUrl);
                assertEquals("http://localhost:9000/presigned-url", downloadUrl);

                System.out.println("FULL END-TO-END PIPELINE VERIFIED SUCCESSFULLY");
        }
}

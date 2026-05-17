package com.digitalasset.product_service.service;

import com.digitalasset.product_service.client.DownloadServiceClient;
import com.digitalasset.product_service.client.PaymentServiceClient;
import com.digitalasset.product_service.dto.response.ApiResponse;
import com.digitalasset.product_service.entity.*;
import com.digitalasset.product_service.repository.FileRepository;
import com.digitalasset.product_service.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileStorageServiceTest {

    @Mock
    private FileRepository fileRepository;

    @Mock
    private MinioService minioService;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private FileValidationService fileValidationService;

    @Mock
    private ScanMessagePublisher scanMessagePublisher;

    @Mock
    private DownloadServiceClient downloadServiceClient;

    @Mock
    private PaymentServiceClient paymentServiceClient;

    @InjectMocks
    private FileStorageService fileStorageService;

    @Test
    void uploadAndProcessFile_ShouldUploadSuccessfully() throws Exception {

        ReflectionTestUtils.setField(
                fileStorageService,
                "quarantineBucket",
                "quarantine"
        );

        UUID productId = UUID.randomUUID();

        Product product = Product.builder()
                .id(productId)
                .build();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.png",
                "image/png",
                "hello".getBytes()
        );

        when(productRepository.findById(productId))
                .thenReturn(Optional.of(product));

        when(minioService.getPresignedUrlFromBucket(any(), any()))
                .thenReturn("http://localhost/file");

        when(fileRepository.save(any(FileEntity.class)))
                .thenAnswer(i -> i.getArgument(0));

        FileEntity result = fileStorageService.uploadAndProcessFile(
                productId,
                file,
                "PREVIEW"
        );

        assertThat(result).isNotNull();
        assertThat(result.getFileType()).isEqualTo("PREVIEW");

        verify(fileValidationService)
                .validateFileForType(file, "PREVIEW");

        verify(scanMessagePublisher)
                .publishScanJob(any());
    }

    @Test
    void getFile_WhenExists_ShouldReturnFile() {

        UUID uuid = UUID.randomUUID();

        FileEntity file = FileEntity.builder()
                .uuid(uuid)
                .status(FileStatus.ACTIVE)
                .build();

        when(fileRepository.findByUuidAndStatus(uuid, FileStatus.ACTIVE))
                .thenReturn(Optional.of(file));

        FileEntity result = fileStorageService.getFile(uuid);

        assertThat(result.getUuid()).isEqualTo(uuid);
    }

    @Test
    void getFile_WhenNotFound_ShouldThrow() {

        UUID uuid = UUID.randomUUID();

        when(fileRepository.findByUuidAndStatus(uuid, FileStatus.ACTIVE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                fileStorageService.getFile(uuid)
        )
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("File not found");
    }

    @Test
    void deleteFile_ShouldMarkDeleted() {

        UUID uuid = UUID.randomUUID();

        FileEntity file = FileEntity.builder()
                .uuid(uuid)
                .status(FileStatus.ACTIVE)
                .storageBucket("bucket")
                .objectKey("file.png")
                .build();

        when(fileRepository.findByUuidAndStatus(uuid, FileStatus.ACTIVE))
                .thenReturn(Optional.of(file));

        fileStorageService.deleteFile(uuid);

        assertThat(file.getStatus())
                .isEqualTo(FileStatus.DELETED);

        verify(fileRepository).save(file);
    }

    @Test
    void getSecureDownloadUrl_WhenOwned_ShouldReturnUrl() {

        ReflectionTestUtils.setField(
                fileStorageService,
                "sourceBucket",
                "source"
        );

        UUID uuid = UUID.randomUUID();

        Product product = Product.builder()
                .id(UUID.randomUUID())
                .status(ProductStatus.APPROVED)
                .build();

        FileEntity file = FileEntity.builder()
                .uuid(uuid)
                .product(product)
                .fileType("SOURCE")
                .storageBucket("source")
                .objectKey("abc/file.zip")
                .status(FileStatus.ACTIVE)
                .build();

        when(fileRepository.findByUuidAndStatus(uuid, FileStatus.ACTIVE))
                .thenReturn(Optional.of(file));

        when(paymentServiceClient.checkOwnership(any(), any()))
                .thenReturn(true);

        when(minioService.getPresignedUrlFromBucket(
                any(),
                any(),
                anyLong(),
                any(TimeUnit.class)
        )).thenReturn("http://download");

        String url = fileStorageService.getSecureDownloadUrl(
                uuid,
                "user1"
        );

        assertThat(url).isEqualTo("http://download");
    }
}
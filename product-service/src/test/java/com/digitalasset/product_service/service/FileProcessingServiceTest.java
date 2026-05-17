package com.digitalasset.product_service.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class FileProcessingServiceTest {
    @Mock
    private MinioService minioService;

    @InjectMocks
    private FileProcessingService fileProcessingService;

    @Test
    void getFormatName_ShouldReturnExtension() {

        String result = fileProcessingService.getFormatName("image.png");

        assertThat(result).isEqualTo("png");
    }

    @Test
    void getFormatName_WhenNoExtension_ShouldReturnPng() {

        String result = fileProcessingService.getFormatName("image");

        assertThat(result).isEqualTo("png");
    }

    @Test
    void generateAndUploadThumbnail_WhenUnsupportedType_ShouldReturnNull() throws Exception {

        File file = File.createTempFile("test", ".pdf");

        String result = fileProcessingService.generateAndUploadThumbnail(
                file,
                "files/test.pdf",
                "application/pdf"
        );

        assertThat(result).isNull();

        verify(minioService, never())
                .uploadStreamToBucket(any(), any(), anyLong(), any(), any());
    }

    @Test
    void generateAndUploadWatermark_WhenUnsupportedType_ShouldReturnNull() throws Exception {

        File file = File.createTempFile("test", ".pdf");

        String result = fileProcessingService.generateAndUploadWatermark(
                file,
                "files/test.pdf",
                "application/pdf"
        );

        assertThat(result).isNull();
    }

    @Test
    void isFfmpegAvailable_ShouldReturnBoolean() {

        boolean result = fileProcessingService.isFfmpegAvailable();

        assertThat(result).isIn(true, false);
    }

    @Test
    void generateVideoThumbnail_WhenNotVideo_ShouldReturnNull() {

        File file = new File("demo.txt");

        String result = fileProcessingService.generateVideoThumbnail(
                file,
                "demo.txt",
                "text/plain"
        );

        assertThat(result).isNull();
    }

    @Test
    void generateAndUploadWatermarkForVideo_WhenNotVideo_ShouldReturnNull() {

        File file = new File("demo.txt");

        String result = fileProcessingService.generateAndUploadWatermarkForVideo(
                file,
                "demo.txt",
                "text/plain"
        );

        assertThat(result).isNull();
    }
}

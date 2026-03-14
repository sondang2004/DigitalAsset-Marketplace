package com.digitalasset.product_service.service;

import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class FileValidationServiceTest {

    private FileValidationService fileValidationService;

    @BeforeEach
    void setUp() {
        fileValidationService = new FileValidationService();
    }

    @Test
    void testValidFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.png",
                "image/png",
                new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A } // valid PNG header
        );
        // Should not throw exception
        fileValidationService.validateFile(file);
    }

    @Test
    void testFileTooLarge() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.png",
                "image/png",
                new byte[0]) {
            @Override
            public long getSize() {
                return 501L * 1024 * 1024;
            }
        };

        AppException exception = assertThrows(AppException.class, () -> {
            fileValidationService.validateFileSize(file);
        });

        assertEquals(ErrorCode.FILE_TOO_LARGE, exception.getErrorCode());
    }

    @Test
    void testInvalidExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "malicious.exe",
                "application/x-msdownload",
                "dummy content".getBytes());

        AppException exception = assertThrows(AppException.class, () -> {
            fileValidationService.validateExtension(file);
        });

        assertEquals(ErrorCode.INVALID_FILE_FORMAT, exception.getErrorCode());
    }

    @Test
    void testInvalidMimeType() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "fake.png",
                "image/png",
                "this is text content".getBytes());

        AppException exception = assertThrows(AppException.class, () -> {
            fileValidationService.validateMimeType(file);
        });

        assertEquals(ErrorCode.INVALID_FILE_FORMAT, exception.getErrorCode());
    }
}

package com.digitalasset.user_service.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class FileStorageServiceTest {

    @InjectMocks
    private FileStorageService fileStorageService;

    @Test
    void saveAvatarAsBase64_ShouldReturnBase64WithMimeType() throws IOException {
        byte[] content = "fakeimage".getBytes();
        MultipartFile file = new MockMultipartFile("file", "avatar.jpg", "image/jpeg", content);
        String result = fileStorageService.saveAvatarAsBase64(file);
        String expected = "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(content);
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void saveAvatarAsBase64_WhenMimeTypeNull_ShouldDefaultToJpeg() throws IOException {
        byte[] content = "fakeimage".getBytes();
        MultipartFile file = new MockMultipartFile("file", "avatar.jpg", null, content);
        String result = fileStorageService.saveAvatarAsBase64(file);
        String expected = "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(content);
        assertThat(result).isEqualTo(expected);
    }
}
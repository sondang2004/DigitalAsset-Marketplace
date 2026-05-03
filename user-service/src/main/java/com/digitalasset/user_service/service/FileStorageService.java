package com.digitalasset.user_service.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Base64;

@Service
@Slf4j
public class FileStorageService {

    public String saveAvatarAsBase64(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        String base64 = Base64.getEncoder().encodeToString(bytes);
        String mimeType = file.getContentType();
        if (mimeType == null) {
            mimeType = "image/jpeg"; // fallback
        }
        return "data:" + mimeType + ";base64," + base64;
    }
}
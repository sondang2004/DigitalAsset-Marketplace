package com.digitalasset.product_service.service;

import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.List;

@Service
@Slf4j
public class FileValidationService {

    private final Tika tika = new Tika();

    private static final List<String> ALLOWED_MIME_TYPES = List.of(
            "image/png", "image/jpeg", "video/mp4","image/webp", "video/quicktime",
            "application/zip", "application/x-zip-compressed",
            "application/x-zip", "application/pdf",
            "application/x-rar-compressed"   );

    private static final List<String> PREVIEW_ALLOWED_MIME_TYPES = List.of(
            "image/png", "image/jpeg", "video/mp4", "image/webp", "video/quicktime"
    );

    private static final List<String> REJECTED_EXTENSIONS = List.of(
            ".exe", ".bat", ".sh", ".php", ".cmd", ".msi", ".jar");

    private static final long MAX_FILE_SIZE = 500 * 1024 * 1024; // 500MB

    public void validateFile(MultipartFile file) {
        validateFileSize(file);
        validateExtension(file);
        validateMimeType(file);
    }

    public void validateFileForType(MultipartFile file, String fileType) {
        validateFile(file);

        String mimeType = detectMimeType(file);

        if ("PREVIEW".equals(fileType)) {
            // Preview chỉ chấp nhận image/video
            if (!PREVIEW_ALLOWED_MIME_TYPES.contains(mimeType)) {
                log.warn("Preview file type not allowed: {}", mimeType);
                throw new AppException(ErrorCode.INVALID_PREVIEW_FILE_TYPE);
            }
        }
    }

    public void validateFileSize(MultipartFile file) {
        if (file.getSize() > MAX_FILE_SIZE) {
            log.warn("File size exceeds limit: {}", file.getSize());
            throw new AppException(ErrorCode.FILE_TOO_LARGE);
        }
    }

    public void validateExtension(MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null) {
            throw new AppException(ErrorCode.INVALID_FILE_FORMAT);
        }

        String lowerCaseName = originalFilename.toLowerCase();
        for (String ext : REJECTED_EXTENSIONS) {
            if (lowerCaseName.endsWith(ext)) {
                log.warn("Rejected file extension: {}", originalFilename);
                throw new AppException(ErrorCode.INVALID_FILE_FORMAT);
            }
        }
    }

    public void validateMimeType(MultipartFile file) {
        String mimeType = detectMimeType(file);
        if (!ALLOWED_MIME_TYPES.contains(mimeType)) {
            log.warn("Rejected MIME type: {}", mimeType);
            throw new AppException(ErrorCode.INVALID_FILE_FORMAT);
        }
    }

    private String detectMimeType(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            return tika.detect(inputStream);
        } catch (Exception e) {
            log.error("Failed to detect MIME type", e);
            throw new AppException(ErrorCode.INVALID_FILE_FORMAT);
        }
    }
}

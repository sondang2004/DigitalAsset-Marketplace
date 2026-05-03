package com.digitalasset.payment_service.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
@Slf4j
public class FileStorageService {
    @Value("${app.storage.report-evidence-path:./uploads/reports}")
    private String storagePath;

    public String storeEvidenceFile(MultipartFile file, UUID reportId) throws IOException {
        Path dir = Paths.get(storagePath);
        log.info("Saving file to directory: {}", dir.toAbsolutePath());
        if (!Files.exists(dir)) {
            Files.createDirectories(dir);
            log.info("Directory created");
        }
        String filename = reportId + "_" + System.currentTimeMillis() + "_" + file.getOriginalFilename();
        Path destination = dir.resolve(filename);
        Files.copy(file.getInputStream(), destination);
        log.info("File saved: {}", destination);
        return destination.toAbsolutePath().toString();
    }
}
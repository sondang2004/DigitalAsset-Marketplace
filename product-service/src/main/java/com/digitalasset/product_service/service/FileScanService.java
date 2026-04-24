package com.digitalasset.product_service.service;

import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileSecurityStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.time.LocalDateTime;

@Service
@Slf4j
public class FileScanService {

    public void scanFile(File file, FileEntity fileEntity) {
        log.info("Starting ClamAV scan for file: {}", file.getAbsolutePath());
        fileEntity.setSecurityStatus(FileSecurityStatus.SCANNING.name());

        try {
            ProcessBuilder pb = new ProcessBuilder("clamscan", "--no-summary", file.getPath());
            pb.redirectErrorStream(true);
            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }

            int exitCode = process.waitFor();
            log.debug("ClamAV scan output: \n{}", output);

            if (exitCode == 0) {
                log.info("Scan CLEAN for file: {}", file.getName());
                fileEntity.setSecurityStatus(FileSecurityStatus.CLEAN.name());
            } else if (exitCode == 1) {
                log.warn("Scan INFECTED for file: {}. Output: {}", file.getName(), output);
                fileEntity.setSecurityStatus(FileSecurityStatus.INFECTED.name());
            } else {
                log.error("ClamAV error (exit code {}). Output: {}", exitCode, output);
                // Treat scanning errors cautiously, either leave as SCANNING to retry, or
                //   REJECTED.
                fileEntity.setSecurityStatus(FileSecurityStatus.REJECTED.name());
            }

        } catch (Exception e) {
            log.error("Failed to run clamscan on file: {}", file.getAbsolutePath(), e);
            fileEntity.setSecurityStatus(FileSecurityStatus.REJECTED.name());
        }

        fileEntity.setScanDate(LocalDateTime.now());
        fileEntity.setScanEngine("ClamAV");
    }
}

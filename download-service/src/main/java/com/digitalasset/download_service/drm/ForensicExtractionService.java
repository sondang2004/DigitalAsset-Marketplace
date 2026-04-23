package com.digitalasset.download_service.drm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ForensicExtractionService {

    private final FingerprintService fingerprintService;

    public ExtractionResult extractIdentity(InputStream fileStream, String mimeType, String suspectFileHash) {
        log.info("Starting forensic extraction for mimeType: {}, suspectHash: {}", mimeType, suspectFileHash);
        
        // This is a stub for the full extraction logic.
        // In a complete system, we would:
        // 1. Check metadata (PDFBox getCustomMetadataValue)
        // 2. Check ZIP comments or hidden files.
        // 3. Scan LSB for image.
        // 4. Try string scanning for fallback metadata.

        // Simulating the extraction of the AES payload from the file bytes
        String extractedEncryptedPayload = "simulated_extracted_payload"; 
        
        try {
            String decodedRaw = fingerprintService.decryptPayload(extractedEncryptedPayload);
            String[] parts = decodedRaw.split("\\|");
            if (parts.length >= 5) {
                String originalHash = parts[4];
                boolean isExactLeak = suspectFileHash != null && suspectFileHash.equalsIgnoreCase(originalHash);
                log.info("Forensic Hash Check: isExactLeak = {} (original: {}, suspect: {})", isExactLeak, originalHash, suspectFileHash);

                return new ExtractionResult(
                        UUID.fromString(parts[0]),
                        UUID.fromString(parts[1]),
                        parts[2],
                        parts[3],
                        originalHash
                );
            }
        } catch (Exception e) {
            log.error("Failed to decrypt or parse the extracted payload", e);
        }

        return null;
    }

    public record ExtractionResult(
            UUID userId,
            UUID productId,
            String timestamp,
            String deviceFingerprint,
            String originalFileHash
    ) {}
}

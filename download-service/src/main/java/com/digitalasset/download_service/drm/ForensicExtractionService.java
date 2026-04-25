package com.digitalasset.download_service.drm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class ForensicExtractionService {

    private final FingerprintService fingerprintService;

    /**
     * Trích xuất watermark từ file nghi ngờ.
     * @param fileBytes nội dung file
     * @param originalFilename tên file (để xác định loại)
     * @return ExtractionResult hoặc null nếu không tìm thấy
     */
    public ExtractionResult extractIdentity(byte[] fileBytes, String originalFilename) {
        String lowerName = originalFilename != null ? originalFilename.toLowerCase() : "";
        try {
            if (lowerName.endsWith(".pdf")) {
                return extractFromPdf(fileBytes);
            } else if (lowerName.endsWith(".zip")) {
                return extractFromZip(fileBytes);
            } else {
                // Thử fallback trước, nếu không thì thử LSB (ảnh)
                ExtractionResult result = extractFromFallback(fileBytes);
                if (result != null) return result;
                if (lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
                    return extractFromImage(fileBytes);
                }
                return null;
            }
        } catch (Exception e) {
            log.error("Extraction failed for file: {}", originalFilename, e);
            return null;
        }
    }

    // ========== PDF extraction ==========
    private ExtractionResult extractFromPdf(byte[] fileBytes) throws IOException {
        try (PDDocument document = PDDocument.load(fileBytes)) {
            PDDocumentInformation info = document.getDocumentInformation();
            String customMetadata = info.getCustomMetadataValue("DRM_TRACKER");
            if (customMetadata != null && !customMetadata.isEmpty()) {
                String decrypted = fingerprintService.decryptPayload(customMetadata);
                return parsePayload(decrypted);
            }
        } catch (Exception e) {
            log.warn("PDF extraction error", e);
        }
        return null;
    }

    // ========== ZIP extraction ==========
    private ExtractionResult extractFromZip(byte[] fileBytes) throws IOException {
        File tempZip = File.createTempFile("extract_", ".zip");
        try (FileOutputStream fos = new FileOutputStream(tempZip)) {
            fos.write(fileBytes);
        }
        try (ZipFile zipFile = new ZipFile(tempZip)) {
            // 1. Kiểm tra comment
            String comment = zipFile.getComment();
            log.info("ZIP comment: '{}'", comment);
            if (comment != null && comment.startsWith("DRM: ")) {
                String encrypted = comment.substring(5);
                log.info("Found DRM in comment, encrypted payload: {}", encrypted);
                try {
                    String decrypted = fingerprintService.decryptPayload(encrypted);
                    log.info("Decrypted payload: {}", decrypted);
                    ExtractionResult result = parsePayload(decrypted);
                    if (result != null) return result;
                } catch (Exception e) {
                    log.error("Failed to decrypt comment payload", e);
                }
            } else {
                log.warn("No DRM comment found or comment is null");
            }

            // 2. Kiểm tra entry ẩn .manifest.sys
            ZipEntry hidden = zipFile.getEntry(".manifest.sys");
            if (hidden != null) {
                log.info("Found .manifest.sys entry");
                try (InputStream is = zipFile.getInputStream(hidden)) {
                    String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    log.info("Hidden entry content: '{}'", content);
                    try {
                        String decrypted = fingerprintService.decryptPayload(content.trim());
                        log.info("Decrypted hidden payload: {}", decrypted);
                        ExtractionResult result = parsePayload(decrypted);
                        if (result != null) return result;
                    } catch (Exception e) {
                        log.error("Failed to decrypt hidden entry", e);
                    }
                }
            } else {
                log.warn("No .manifest.sys entry found");
            }

            ZipEntry notice = zipFile.getEntry("drm_notice.txt");
            if (notice != null) {
                try (InputStream is = zipFile.getInputStream(notice)) {
                    String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    if (content.contains("DRM_PAYLOAD: ")) {
                        String encrypted = content.substring(content.indexOf("DRM_PAYLOAD: ") + 13).trim();
                        try {
                            String decrypted = fingerprintService.decryptPayload(encrypted);
                            ExtractionResult result = parsePayload(decrypted);
                            if (result != null) return result;
                        } catch (Exception e) {
                            log.error("Failed to decrypt notice entry", e);
                        }
                    }
                }
            }

            // 3. Quét các file text trong zip
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName().toLowerCase();
                if (!entry.isDirectory() && (name.endsWith(".txt") || name.endsWith(".json") || name.endsWith(".md"))) {
                    try (InputStream is = zipFile.getInputStream(entry)) {
                        String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                        int start = content.indexOf("/* DRM: ");
                        if (start != -1) {
                            int end = content.indexOf(" */", start);
                            if (end != -1) {
                                String encrypted = content.substring(start + 8, end);
                                log.info("Found DRM in text file {}: {}", name, encrypted);
                                try {
                                    String decrypted = fingerprintService.decryptPayload(encrypted);
                                    log.info("Decrypted: {}", decrypted);
                                    ExtractionResult result = parsePayload(decrypted);
                                    if (result != null) return result;
                                } catch (Exception e) {
                                    log.error("Failed to decrypt text file payload", e);
                                }
                            }
                        }
                    }
                }
            }

            log.warn("No watermark found in ZIP after all checks");
            return null;
        } finally {
            tempZip.delete();
        }
    }

    // ========== Fallback (text at end of file) ==========
    private ExtractionResult extractFromFallback(byte[] fileBytes) {
        int length = Math.min(fileBytes.length, 2000);
        byte[] tail = Arrays.copyOfRange(fileBytes, fileBytes.length - length, fileBytes.length);
        String tailStr = new String(tail, StandardCharsets.UTF_8);
        int start = tailStr.lastIndexOf("--- DRM_PAYLOAD [");
        if (start == -1) return null;
        int end = tailStr.indexOf("] ---", start);
        if (end == -1) return null;
        String encrypted = tailStr.substring(start + 17, end);
        try {
            String decrypted = fingerprintService.decryptPayload(encrypted);
            return parsePayload(decrypted);
        } catch (Exception e) {
            log.error("Fallback decryption failed", e);
            return null;
        }
    }

    // ========== Image LSB extraction (chỉ demo, không triển khai đầy đủ) ==========
    private ExtractionResult extractFromImage(byte[] fileBytes) {
        try (ByteArrayInputStream bais = new ByteArrayInputStream(fileBytes)) {
            BufferedImage image = ImageIO.read(bais);
            if (image == null) return null;

            int width = image.getWidth();
            // Chỉ đọc tối đa 5000 pixel (tương đương payload 500 byte)
            int maxPixels = 5000;
            int pixelCount = 0;

            ByteArrayOutputStream payloadBuffer = new ByteArrayOutputStream();
            int currentByte = 0;
            int bitIndex = 0;

            outer:
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < width; x++) {
                    if (pixelCount >= maxPixels) break outer;
                    int rgb = image.getRGB(x, y);
                    int blue = rgb & 0xFF;
                    int bit = blue & 1;
                    currentByte = (currentByte << 1) | bit;
                    bitIndex++;
                    if (bitIndex == 8) {
                        payloadBuffer.write(currentByte);
                        currentByte = 0;
                        bitIndex = 0;
                        // Kiểm tra marker kết thúc
                        byte[] partial = payloadBuffer.toByteArray();
                        String partialStr = new String(partial, StandardCharsets.UTF_8);
                        if (partialStr.contains("||EOF")) {
                            break outer;
                        }
                    }
                    pixelCount++;
                }
            }

            byte[] payloadBytes = payloadBuffer.toByteArray();
            String raw = new String(payloadBytes, StandardCharsets.UTF_8);
            int endIdx = raw.indexOf("||EOF");
            if (endIdx > 0) {
                raw = raw.substring(0, endIdx);
                String decrypted = fingerprintService.decryptPayload(raw);
                return parsePayload(decrypted);
            } else {
                log.warn("Image extraction: '||EOF' not found after {} pixels", pixelCount);
            }
        } catch (Exception e) {
            log.error("Image LSB extraction failed", e);
        }
        return null;
    }

    // ========== Helper: parse payload ==========
    private ExtractionResult parsePayload(String decrypted) {
        if (decrypted == null) return null;
        String[] parts = decrypted.split("\\|");
        if (parts.length >= 5) {
            try {
                return new ExtractionResult(
                        UUID.fromString(parts[0]),
                        UUID.fromString(parts[1]),
                        parts[2],
                        parts[3],
                        parts[4]
                );
            } catch (IllegalArgumentException e) {
                log.warn("Invalid UUID in payload: {}", e.getMessage());
            }
        }
        return null;
    }

    // ========== Record kết quả ==========
    public record ExtractionResult(UUID userId, UUID productId, String timestamp,
                                   String deviceFingerprint, String originalFileHash) {}
}
package com.digitalasset.download_service.utils;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

class WatermarkGeneratorTest {

    private final WatermarkGenerator watermarkGenerator = new WatermarkGenerator();

    @Test
    void testApplyWatermark() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String deviceFingerprint = "dev-hash";
        String timestamp = "2026-03-01T12:00:00Z";

        String originalData = "test-file-content";
        InputStream rawStream = new ByteArrayInputStream(originalData.getBytes(StandardCharsets.UTF_8));

        InputStream resultStream = watermarkGenerator.applyWatermark(rawStream, userId, productId, deviceFingerprint,
                timestamp);
        String resultString = new String(resultStream.readAllBytes(), StandardCharsets.UTF_8);

        System.out.println("Resulting watermark string: \n" + resultString);

        assertTrue(resultString.startsWith("--- VISIBLE WM: [User: "));
        assertTrue(resultString.contains(productId.toString()));
        assertTrue(resultString.contains("test-file-content"));
        assertTrue(resultString.endsWith("] ---"));
    }
}

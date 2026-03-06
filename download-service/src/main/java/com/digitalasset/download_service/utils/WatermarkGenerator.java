package com.digitalasset.download_service.utils;

import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class WatermarkGenerator {

    /**
     * Embeds a basic personalization string metadata as a file header.
     * In a robust production setting, this would manipulate internal zip bytes
     * or utilize image stenography depending on the file type mapping.
     */
    public InputStream applyWatermark(InputStream decryptedStream, UUID userId, String licenseId,
            String deviceFingerprint, String timestamp) {
        String watermarkPayload = String.format(
                "--- WATERMARK META: [User: %s | License: %s | Device: %s | Time: %s] ---\n",
                userId.toString(), licenseId, deviceFingerprint, timestamp);

        byte[] watermarkBytes = watermarkPayload.getBytes(StandardCharsets.UTF_8);
        ByteArrayInputStream headerStream = new ByteArrayInputStream(watermarkBytes);

        return new SequenceInputStream(headerStream, decryptedStream);
    }
}

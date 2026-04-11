package com.digitalasset.download_service.utils;

import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

@Component
public class WatermarkGenerator {

    /**
     * Applies dual-layer watermarking to the stream on-the-fly.
     * Layer 1 (Visible/Header): Prepends standard metadata.
     * Layer 2 (Invisible/Deep): Appends a trace payload at the end of the byte stream.
     */
    public InputStream applyWatermark(InputStream decryptedStream, UUID userId, UUID productId,
                                      String deviceFingerprint, String timestamp) {

        String visiblePayload = String.format(
                "--- VISIBLE WM: [User: %s | Product: %s | Device: %s | Time: %s] ---\n",
                userId.toString(), productId.toString(), deviceFingerprint, timestamp);

        String invisiblePayload = String.format(
                "\n--- INVISIBLE WM: DEEP-TRACE [%s:%s:%s] ---",
                userId.toString(), productId.toString(), timestamp);

        ByteArrayInputStream headerStream = new ByteArrayInputStream(visiblePayload.getBytes(StandardCharsets.UTF_8));
        ByteArrayInputStream footerStream = new ByteArrayInputStream(invisiblePayload.getBytes(StandardCharsets.UTF_8));

        return new SequenceInputStream(Collections.enumeration(
                Arrays.asList(headerStream, decryptedStream, footerStream)
        ));
    }
}
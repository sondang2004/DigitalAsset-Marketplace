package com.digitalasset.download_service.drm;

import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

@Component
public class FallbackWatermarkProcessor implements WatermarkProcessor {

    @Override
    public boolean supports(String mimeType) {
        return true; // Used as fallback for anything
    }

    @Override
    public InputStream process(InputStream input, String fingerprintPayload) throws Exception {
        // Safe degradation: just stream the original file, or at best append a simple footer.
        // For DRM tracking without breaking structural files invisibly, we will append to the stream.
        String invisiblePayload = String.format("\n--- DRM_PAYLOAD [%s] ---", fingerprintPayload);
        ByteArrayInputStream footerStream = new ByteArrayInputStream(invisiblePayload.getBytes(StandardCharsets.UTF_8));
        return new SequenceInputStream(Collections.enumeration(Arrays.asList(input, footerStream)));
    }
}

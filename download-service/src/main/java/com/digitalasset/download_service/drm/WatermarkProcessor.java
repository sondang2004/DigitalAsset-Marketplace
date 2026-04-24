package com.digitalasset.download_service.drm;

import java.io.InputStream;

public interface WatermarkProcessor {
    boolean supports(String mimeType);
    InputStream process(InputStream input, String fingerprintPayload) throws Exception;
}

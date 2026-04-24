package com.digitalasset.download_service.drm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class WatermarkEngine {

    private final List<WatermarkProcessor> processors;
    private final FallbackWatermarkProcessor fallbackProcessor;

    // To prevent OOM, large files skip dynamic memory processing
    private static final long MAX_DYNAMIC_SIZE_BYTES = 50 * 1024 * 1024; // 50MB

    public InputStream applyWatermark(InputStream source, String mimeType, String payload, long fileSize) throws Exception {
        if (fileSize > MAX_DYNAMIC_SIZE_BYTES) {
            log.warn("File too large ({} bytes). Using fallback processor to prevent OOM.", fileSize);
            return fallbackProcessor.process(source, payload);
        }

        WatermarkProcessor targetProcessor = processors.stream()
                .filter(p -> !(p instanceof FallbackWatermarkProcessor) && p.supports(mimeType))
                .findFirst()
                .orElse(fallbackProcessor);

        log.info("Using processor {} for MIME {}", targetProcessor.getClass().getSimpleName(), mimeType);
        return targetProcessor.process(source, payload);
    }
}

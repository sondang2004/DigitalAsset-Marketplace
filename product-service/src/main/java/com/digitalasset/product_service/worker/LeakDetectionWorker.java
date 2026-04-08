package com.digitalasset.product_service.worker;

import com.digitalasset.product_service.entity.License;
import com.digitalasset.product_service.entity.LicenseStatus;
import com.digitalasset.product_service.repository.LicenseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class LeakDetectionWorker {

    private static final Logger log = LoggerFactory.getLogger(LeakDetectionWorker.class);
    private final LicenseRepository licenseRepository;

    public LeakDetectionWorker(LicenseRepository licenseRepository) {
        this.licenseRepository = licenseRepository;
    }

    /**
     * Listens for leak detection events.
     * Payload typically contains the storage bucket/key of a reported leaked asset.
     */
    @RabbitListener(queues = "leak.report.queue", ackMode = "AUTO")
    public void processLeakedFile(String storageKey) {
        log.info("Processing suspected leaked file: {}", storageKey);

        try {
            // Simulated extraction of the DEEP-TRACE watermark payload
            // String watermarkContent = extractWatermarkFromStorage(storageKey);
            String mockExtractedWatermark = "--- INVISIBLE WM: DEEP-TRACE [00000000-0000-0000-0000-000000000001:11111111-1111-1111-1111-111111111111:1700000000] ---";
            
            Pattern pattern = Pattern.compile("DEEP-TRACE \\[(.*?):(.*?):.*?\\]");
            Matcher matcher = pattern.matcher(mockExtractedWatermark);
            
            if (matcher.find()) {
                UUID userId = UUID.fromString(matcher.group(1));
                UUID productId = UUID.fromString(matcher.group(2));
                
                log.warn("Watermark traced back to User: {}, Product: {}", userId, productId);
                
                revokeLicense(userId, productId);
            } else {
                log.warn("No traceable watermark found in file: {}", storageKey);
            }

        } catch (Exception e) {
            log.error("Leak detection failed for file {}: {}", storageKey, e.getMessage());
        }
    }

    private void revokeLicense(UUID userId, UUID productId) {
        licenseRepository.findByBuyerIdAndProductId(userId, productId)
                .ifPresentOrElse(license -> {
                    if (license.getStatus() != LicenseStatus.REVOKED) {
                        license.setStatus(LicenseStatus.REVOKED);
                        licenseRepository.save(license);
                        log.info("License automatically REVOKED for User {} - Product {}", userId, productId);
                    } else {
                        log.info("License already revoked for User {} - Product {}", userId, productId);
                    }
                }, () -> log.error("Trace triggered but no matching license found for User {} - Product {}", userId, productId));
    }
}

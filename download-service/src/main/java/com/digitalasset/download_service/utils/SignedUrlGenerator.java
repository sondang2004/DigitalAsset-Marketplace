package com.digitalasset.download_service.utils;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Component
public class SignedUrlGenerator {

    @Value("${app.security.signed-url-secret}")
    private String secretKey;

    private static final String HMAC_ALGO = "HmacSHA256";

    public String generateSignature(UUID productId, long expiryTimestamp) {
        try {
            String payload = productId.toString() + "|" + expiryTimestamp;
            Mac mac = Mac.getInstance(HMAC_ALGO);
            SecretKeySpec secretKeySpec = new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), HMAC_ALGO);
            mac.init(secretKeySpec);

            byte[] hmacBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hmacBytes);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate URL signature", e);
        }
    }

    public boolean verifySignature(UUID productId, long expiryTimestamp, String signature) {
        if (Instant.now().getEpochSecond() > expiryTimestamp) {
            return false; // Expired
        }
        String expectedSignature = generateSignature(productId, expiryTimestamp);
        return expectedSignature.equals(signature);
    }
}

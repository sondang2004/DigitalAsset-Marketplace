package com.digitalasset.download_service.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Service
public class TokenService {

    @Value("${security.hmac.secret:SuperSecretHmacKey123!}")
    private String hmacSecret;

    private static final String HMAC_ALGO = "HmacSHA256";

    /**
     * Generates a strict HMAC-bound token.
     * Binding: HMAC(userId + productId + ipAddress + deviceFingerprint + expires)
     * Format: Base64(userId:productId:expires).Base64(HMAC)
     */
    public String generateToken(UUID userId, UUID productId, String ipAddress, String deviceFingerprint, long ttlSeconds) {
        long expires = Instant.now().plusSeconds(ttlSeconds).getEpochSecond();

        String payload = userId.toString() + ":" + productId.toString() + ":" + expires;
        String b64Payload = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));

        String signatureBasis = userId.toString() + productId.toString() + ipAddress + deviceFingerprint + expires;
        String b64Signature = calculateHmac(signatureBasis);

        return b64Payload + "." + b64Signature;
    }

    public Mono<UUID> validateTokenReactive(String token, UUID userId, String ipAddress, String deviceFingerprint) {
        return Mono.fromCallable(() -> validateToken(token, userId, ipAddress, deviceFingerprint));
    }

    /**
     * Validates an HMAC token against the user's current IP and Device.
     * Returns the productId if valid, throws Exception if invalid or expired.
     */
    public UUID validateToken(String token, UUID userId, String ipAddress, String deviceFingerprint) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 2) throw new RuntimeException("Malformed token");

            String payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            String[] payloadParts = payload.split(":");

            UUID tokenUserId = UUID.fromString(payloadParts[0]);
            UUID tokenProductId = UUID.fromString(payloadParts[1]);
            long expires = Long.parseLong(payloadParts[2]);

            if (!userId.equals(tokenUserId)) {
                throw new RuntimeException("Token does not belong to this user");
            }

            if (Instant.now().getEpochSecond() > expires) {
                throw new RuntimeException("Token has expired");
            }

            String signatureBasis = tokenUserId.toString() + tokenProductId.toString() + ipAddress + deviceFingerprint + expires;
            String expectedSignature = calculateHmac(signatureBasis);

            if (!MessageDigest.isEqual(expectedSignature.getBytes(StandardCharsets.UTF_8), parts[1].getBytes(StandardCharsets.UTF_8))) {
                throw new RuntimeException("Token signature invalid or IP/Device mismatch");
            }

            return tokenProductId;

        } catch (Exception e) {
            throw new RuntimeException("Token validation failed: " + e.getMessage());
        }
    }

    public String generateTokenForFile(UUID fileUuid, UUID userId, String ipAddress, String deviceFingerprint, long ttlSeconds) {
        long expires = Instant.now().plusSeconds(ttlSeconds).getEpochSecond();
        String payload = userId.toString() + ":" + fileUuid.toString() + ":" + expires;
        String b64Payload = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signatureBasis = userId.toString() + fileUuid.toString() + ipAddress + deviceFingerprint + expires;
        String b64Signature = calculateHmac(signatureBasis);
        return b64Payload + "." + b64Signature;
    }

    public UUID validateTokenForFile(String token, UUID userId, String ipAddress, String deviceFingerprint) {
        String[] parts = token.split("\\.");
        if (parts.length != 2) throw new RuntimeException("Malformed token");
        String payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        String[] payloadParts = payload.split(":");
        if (payloadParts.length != 3) throw new RuntimeException("Invalid token payload");
        UUID tokenUserId = UUID.fromString(payloadParts[0]);
        UUID tokenFileUuid = UUID.fromString(payloadParts[1]);
        long expires = Long.parseLong(payloadParts[2]);

        if (!userId.equals(tokenUserId)) throw new RuntimeException("Token does not belong to this user");
        if (Instant.now().getEpochSecond() > expires) throw new RuntimeException("Token expired");

        String signatureBasis = tokenUserId.toString() + tokenFileUuid.toString() + ipAddress + deviceFingerprint + expires;
        String expectedSignature = calculateHmac(signatureBasis);
        if (!MessageDigest.isEqual(expectedSignature.getBytes(StandardCharsets.UTF_8), parts[1].getBytes(StandardCharsets.UTF_8))) {
            throw new RuntimeException("Invalid signature or IP/Device mismatch");
        }
        return tokenFileUuid;
    }

    private String calculateHmac(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            SecretKeySpec secretKeySpec = new SecretKeySpec(hmacSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGO);
            mac.init(secretKeySpec);
            byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
        } catch (Exception e) {
            throw new RuntimeException("Failed to calculate HMAC", e);
        }
    }
}
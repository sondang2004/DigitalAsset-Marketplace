package com.digitalasset.download_service.utils;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

@Component
public class DeviceFingerprintGenerator {

    public String generateFingerprint(String userAgent, String os, String resolution, String ipAddress) {
        try {
            String rawData = String.format("%s|%s|%s|%s", userAgent, os, resolution, ipAddress);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawData.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Failed to generate device fingerprint hash", e);
        }
    }
}

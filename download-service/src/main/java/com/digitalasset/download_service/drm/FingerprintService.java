package com.digitalasset.download_service.drm;

import com.digitalasset.download_service.utils.AES256EncryptionUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FingerprintService {

    @Value("${app.security.encryption-key}")
    private String encryptionKey;

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH = 128; // in bits

    public String generatePayload(UUID userId, UUID productId, String timestamp, String deviceFingerprint, String originalFileHash) {
        String rawPayload = String.join("|", userId.toString(), productId.toString(), timestamp, deviceFingerprint, originalFileHash);
        try {
            return encryptPayload(rawPayload);
        } catch (Exception e) {
            log.error("Failed to generate fingerprint payload", e);
            throw new RuntimeException("Encryption error", e);
        }
    }

    public String decryptPayload(String encryptedPayloadBase64) {
        try {
            byte[] decoded = Base64.getDecoder().decode(encryptedPayloadBase64);
            // Assuming the first 12 bytes are IV
            byte[] iv = new byte[12];
            System.arraycopy(decoded, 0, iv, 0, 12);
            
            byte[] cipherText = new byte[decoded.length - 12];
            System.arraycopy(decoded, 12, cipherText, 0, cipherText.length);
            
            byte[] keyBytes = Base64.getDecoder().decode(encryptionKey);
            SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec);

            byte[] decryptedBytes = cipher.doFinal(cipherText);
            return new String(decryptedBytes, StandardCharsets.UTF_8);

        } catch (Exception e) {
            log.error("Failed to decrypt fingerprint payload", e);
            throw new RuntimeException("Decryption error", e);
        }
    }

    private String encryptPayload(String rawPayload) throws Exception {
        byte[] keyBytes = Base64.getDecoder().decode(encryptionKey);
        SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");

        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec);

        byte[] cipherText = cipher.doFinal(rawPayload.getBytes(StandardCharsets.UTF_8));

        byte[] encryptedWithIv = new byte[12 + cipherText.length];
        System.arraycopy(iv, 0, encryptedWithIv, 0, 12);
        System.arraycopy(cipherText, 0, encryptedWithIv, 12, cipherText.length);

        return Base64.getEncoder().encodeToString(encryptedWithIv);
    }
}

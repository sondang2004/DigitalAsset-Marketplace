package com.digitalasset.download_service.utils;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Component
public class AES256EncryptionUtil {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH = 128; // in bits

    @Value("${app.security.encryption-key}")
    private String encryptionKey;

    /**
     * Reconstitutes an input stream dynamically ciphering the flow.
     * Note: In GCM, the IV (12 bytes) is generally prepended to the file during
     * encryption.
     * This utility assumes the first 12 bytes of the InputStream are the IV.
     */
    public InputStream decryptStream(InputStream encryptedStream) throws Exception {
        return decryptStreamWithKey(encryptedStream, this.encryptionKey);
    }

    public InputStream decryptStreamWithKey(InputStream encryptedStream, String plainKey) throws Exception {
        byte[] iv = new byte[12];
        if (encryptedStream.read(iv) != 12) {
            throw new IllegalArgumentException("Invalid encrypted stream format (Missing IV)"); // NOSONAR
        }

        // If plainKey is longer than needed or base64 encoded, handle generically.
        // We assume 32-byte (256-bit) raw string or similar here based on KeyGen.
        byte[] keyBytes = java.util.Base64.getDecoder().decode(plainKey);
        
        SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
        GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec);

        return new CipherInputStream(encryptedStream, cipher);
    }
}

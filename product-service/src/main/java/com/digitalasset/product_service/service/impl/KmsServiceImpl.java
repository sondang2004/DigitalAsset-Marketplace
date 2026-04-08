package com.digitalasset.product_service.service.impl;

import com.digitalasset.product_service.service.KeyManagementService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Service
public class KmsServiceImpl implements KeyManagementService {

    private static final String ALGORITHM = "AES";

    // In a real production environment, this would be an AWS KMS client call.
    // Here we use a local master key from configuration to simulate KMS wrapping.
    @Value("${security.kms.master-key:12345678901234567890123456789012}")
    private String masterKeyString;

    @Override
    public String encryptAssetKey(String plainAssetKey) {
        try {
            SecretKeySpec secretKey = new SecretKeySpec(masterKeyString.getBytes(), ALGORITHM);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);
            byte[] encryptedBytes = cipher.doFinal(plainAssetKey.getBytes());
            return Base64.getEncoder().encodeToString(encryptedBytes);
        } catch (Exception e) {
            throw new RuntimeException("Error encrypting asset key via KMS", e);
        }
    }

    @Override
    public String decryptAssetKey(String encryptedAssetKey) {
        try {
            SecretKeySpec secretKey = new SecretKeySpec(masterKeyString.getBytes(), ALGORITHM);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey);
            byte[] decryptedBytes = cipher.doFinal(Base64.getDecoder().decode(encryptedAssetKey));
            return new String(decryptedBytes);
        } catch (Exception e) {
            throw new RuntimeException("Error decrypting asset key via KMS", e);
        }
    }

    @Override
    public String generateAssetKey() {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance(ALGORITHM);
            keyGen.init(256); // 256-bit AES strictly enforced
            SecretKey secretKey = keyGen.generateKey();
            return Base64.getEncoder().encodeToString(secretKey.getEncoded());
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate asset key", e);
        }
    }
}

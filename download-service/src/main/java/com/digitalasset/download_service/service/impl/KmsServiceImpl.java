package com.digitalasset.download_service.service.impl;

import com.digitalasset.download_service.service.KmsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Service
public class KmsServiceImpl implements KmsService {

    private static final String ALGORITHM = "AES";

    // Matching the master key used by product-service
    @Value("${security.kms.master-key:12345678901234567890123456789012}")
    private String masterKeyString;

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
}

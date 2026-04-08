package com.digitalasset.download_service.service;

public interface KmsService {
    /**
     * Decrypts the encrypted asset key back to the usable AES key.
     */
    String decryptAssetKey(String encryptedAssetKey);
}

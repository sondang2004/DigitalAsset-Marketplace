package com.digitalasset.product_service.service;

public interface KeyManagementService {
    /**
     * Encrypts a randomly generated asset key with the master KMS key.
     */
    String encryptAssetKey(String plainAssetKey);

    /**
     * Decrypts the encrypted asset key back to the usable AES key.
     */
    String decryptAssetKey(String encryptedAssetKey);

    /**
     * Generates a new random AES asset key.
     */
    String generateAssetKey();
}

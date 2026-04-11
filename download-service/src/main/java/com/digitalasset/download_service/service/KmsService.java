package com.digitalasset.download_service.service;

public interface KmsService {
    String decryptAssetKey(String encryptedAssetKey);
}

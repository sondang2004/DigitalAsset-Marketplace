package com.digitalasset.download_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalProductStorageDto {
    private UUID productId;
    private String objectKey;
    private String storageBucket;
    private String fileHash;
    private String encryptedAssetKey;
    private String contentType;
    private Long fileSize;
    private String originalFilename;
}

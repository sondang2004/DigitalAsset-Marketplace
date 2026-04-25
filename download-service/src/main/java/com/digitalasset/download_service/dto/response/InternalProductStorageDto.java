package com.digitalasset.download_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalProductStorageDto {
    private String objectKey;
    private String storageBucket;
    private String fileHash;
    private String encryptedAssetKey;
    private String contentType;
    private Long fileSize;
    private String originalFilename;
}

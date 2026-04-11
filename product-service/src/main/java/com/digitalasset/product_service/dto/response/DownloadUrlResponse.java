package com.digitalasset.product_service.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DownloadUrlResponse {
    private UUID fileId;
    private String filename;
    private String downloadUrl;
    private Long fileSize;
    private String contentType;
}

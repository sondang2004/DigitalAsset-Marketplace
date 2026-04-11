package com.digitalasset.product_service.dto.response;

import com.digitalasset.product_service.entity.FileEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicFileResponse {
    private UUID id;
    private UUID uuid;
    private String fileType;
    private String originalFilename;
    private String previewUrl;      // URL có watermark (cho public xem)
    private String thumbnailUrl;    // URL thumbnail (nếu có)
    private Long fileSize;
    private String securityStatus;
    private LocalDateTime uploadedAt;

    public static PublicFileResponse fromEntity(FileEntity file, String externalUrl) {
        if (file == null) return null;

        // Ưu tiên watermark, sau đó đến resized (thumbnail)
        String previewUrl = null;
        String thumbnailUrl = null;

        // Nếu có watermark thì dùng làm preview
        if (file.getWatermarkUrl() != null && !file.getWatermarkUrl().isEmpty()) {
            previewUrl = file.getWatermarkUrl();
        }
        // Nếu không có watermark thì dùng resized
        else if (file.getResizedUrl() != null && !file.getResizedUrl().isEmpty()) {
            previewUrl = file.getResizedUrl();
        } else {
            log.warn("File {} has no watermark or resized URL, skipping preview", file.getUuid());
            previewUrl = null;
        }

        if (previewUrl != null && previewUrl.contains("minio:9000")) {
            previewUrl = previewUrl.replace("http://minio:9000", externalUrl);
        }

        if (file.getResizedUrl() != null && !file.getResizedUrl().isEmpty()) {
            thumbnailUrl = file.getResizedUrl();
            if (thumbnailUrl.contains("minio:9000")) {
                thumbnailUrl = thumbnailUrl.replace("http://minio:9000", externalUrl);
            }
        }

        return PublicFileResponse.builder()
                .id(file.getId())
                .uuid(file.getUuid())
                .fileType(file.getFileType())
                .originalFilename(file.getOriginalFilename())
                .previewUrl(previewUrl)
                .thumbnailUrl(thumbnailUrl)
                .fileSize(file.getFileSize())
                .securityStatus(file.getSecurityStatus())
                .uploadedAt(file.getUploadedAt())
                .build();
    }
}

package com.digitalasset.product_service.dto.response;

import com.digitalasset.product_service.entity.FileEntity;
import com.digitalasset.product_service.entity.FileStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileResponse {
    private UUID id;
    private UUID uuid;
    private String fileType;
    private String originalFilename;
    private String originalFileUrl;
    private String watermarkUrl;
    private String resizedUrl;
    private Long fileSize;
    private FileStatus status;
    private String securityStatus;
    private LocalDateTime uploadedAt;

    public static FileResponse fromEntity(FileEntity file) {
        if (file == null) return null;

        return FileResponse.builder()
                .id(file.getId())
                .uuid(file.getUuid())
                .fileType(file.getFileType())
                .originalFilename(file.getOriginalFilename())
                .originalFileUrl(file.getOriginalFileUrl())
                .watermarkUrl(file.getWatermarkUrl())
                .resizedUrl(file.getResizedUrl())
                .fileSize(file.getFileSize())
                .status(file.getStatus())
                .securityStatus(file.getSecurityStatus())
                .uploadedAt(file.getUploadedAt())
                .build();
    }
}

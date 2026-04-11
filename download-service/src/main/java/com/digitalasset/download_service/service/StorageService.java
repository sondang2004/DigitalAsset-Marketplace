package com.digitalasset.download_service.service;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.io.InputStream;

@Service
public class StorageService {

    private final MinioClient minioClient;

    public StorageService(
            @Value("${minio.url}") String minioUrl,
            @Value("${minio.access-key}") String accessKey,
            @Value("${minio.secret-key}") String secretKey) {
        this.minioClient = MinioClient.builder()
                .endpoint(minioUrl)
                .credentials(accessKey, secretKey)
                .build();
    }

    /**
     * Fetch file stream từ bucket cụ thể (support Range request)
     * @param bucket Tên bucket (source-bucket)
     * @param objectKey Đường dẫn object trong bucket
     * @param offset Vị trí bắt đầu (byte)
     * @param length Số byte cần đọc (0 = đến cuối)
     */
    public Mono<InputStream> fetchFileStream(String bucket, String objectKey, long offset, long length) {
        return Mono.fromCallable(() -> {
            GetObjectArgs.Builder builder = GetObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey);

            if (offset > 0) {
                builder.offset(offset);
            }
            if (length > 0) {
                builder.length(length);
            }

            return minioClient.getObject(builder.build());
        });
    }
}
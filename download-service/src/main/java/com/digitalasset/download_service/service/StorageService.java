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

    @Value("${minio.bucket}")
    private String defaultBucket;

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
     * Generates a blocking InputStream fetching chunks from MinIO.
     * We will wrap this into WebFlux DataBuffer Utils in the Download Service.
     */
    public Mono<InputStream> fetchFileStream(String internalPath, long offset, long length) {
        return Mono.fromCallable(() -> {
            GetObjectArgs.Builder builder = GetObjectArgs.builder()
                    .bucket(defaultBucket)
                    .object(internalPath);

            // Construct Range request if requested
            if (offset > 0 || length > 0) {
                // Minio uses offset natively. Length parameter maps to expected bytes count
                // natively.
                builder.offset(offset);
                if (length > 0) {
                    builder.length(length);
                }
            }

            return minioClient.getObject(builder.build());
        });
    }
}

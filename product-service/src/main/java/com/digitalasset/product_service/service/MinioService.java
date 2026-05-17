package com.digitalasset.product_service.service;

import io.minio.*;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class MinioService {

    private final MinioClient minioClient;

    @Value("${minio.url:http://minio:9000}")
    private String minioInternalUrl;

    @Value("${minio.external-url:http://localhost:9000}")
    private String minioExternalUrl;

    @Value("${minio.region:us-east-1}")
    private String region;

    // =========================
    // UPLOAD STREAM
    // =========================
    public void uploadStreamToBucket(
            String targetBucket,
            InputStream stream,
            long size,
            String contentType,
            String objectName) {

        try {
            PutObjectArgs.Builder builder = PutObjectArgs.builder()
                    .bucket(targetBucket)
                    .object(objectName)
                    .contentType(contentType);

            if (size >= 0) {
                builder.stream(stream, size, -1);
            } else {
                long partSize = 10 * 1024 * 1024; // 10MB
                builder.stream(stream, -1, partSize);
            }

            minioClient.putObject(builder.build());

        } catch (Exception e) {
            throw new RuntimeException("MinIO upload failed", e);
        }
    }

    // =========================
    // PRESIGNED URL - FIXED ✅
    // =========================
    public String getPresignedUrlFromBucket(String targetBucket, String objectName, long expiry, TimeUnit unit) {
        try {
            log.info("Generating presigned URL - bucket: {}, object: {}, expiry: {} {}",
                    targetBucket, objectName, expiry, unit);

            String cleanObjectName = objectName.startsWith("/") ? objectName.substring(1) : objectName;

            String url = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(targetBucket)
                            .object(cleanObjectName)
                            .expiry((int) unit.toSeconds(expiry))
                            .build());

            log.info("Generated internal URL: {}", url);

            // ⭐ THAY THẾ URL NỘI BỘ THÀNH EXTERNAL URL
            String externalUrl = replaceInternalUrlWithExternal(url);
            log.info("External URL: {}", externalUrl);

            return externalUrl;

        } catch (Exception e) {
            log.error("Failed to generate presigned URL", e);
            throw new RuntimeException("Failed to generate presigned URL", e);
        }
    }

    // ⭐ Method không có expiry
    public String getPresignedUrlFromBucket(String targetBucket, String objectName) {
        return getPresignedUrlFromBucket(targetBucket, objectName, 7, TimeUnit.DAYS);
    }

    public String getPublicUrlFromBucket(String targetBucket, String objectName) {
        // URL không signature, chỉ dùng khi bucket PUBLIC (preview bucket)
        return String.format("%s/%s/%s", minioExternalUrl, targetBucket, objectName);
    }

    public void deleteObjectFromBucket(String targetBucket, String objectName) {
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(targetBucket)
                            .object(objectName)
                            .build());
            log.debug("Deleted object: {} from bucket: {}", objectName, targetBucket);
        } catch (Exception e) {
            log.error("Failed to delete object: {} from bucket: {}, error: {}", objectName, targetBucket, e.getMessage(), e);
            throw new RuntimeException("Failed to delete object", e);
        }
    }

    public InputStream downloadStreamFromBucket(String targetBucket, String objectName) {
        try {
            GetObjectResponse response = minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(targetBucket)
                            .object(objectName)
                            .build());

            return response;

        } catch (Exception e) {
            log.error("Failed to download object: {} from bucket: {}", objectName, targetBucket, e);
            throw new RuntimeException("Failed to download object", e);
        }
    }

    private String replaceInternalUrlWithExternal(String url) {
        if (url == null) return null;

        if (url.contains(minioInternalUrl)) {
            String replaced = url.replace(minioInternalUrl, minioExternalUrl);
            log.debug("URL replaced: {} -> {}", url, replaced);
            return replaced;
        }

        return url;
    }
}
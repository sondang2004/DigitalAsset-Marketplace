package com.digitalasset.product_service.service;

import io.minio.*;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class MinioService {

    private final MinioClient minioClient;

    @Value("${minio.bucket}")
    private String bucketName;

    // =========================
    // UPLOAD STREAM
    // =========================
    public void uploadStream(
            InputStream stream,
            long size,
            String contentType,
            String objectName) {

        try {

            PutObjectArgs.Builder builder = PutObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectName)
                    .contentType(contentType);

            // ✅ handle unknown size stream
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
    // PRESIGNED URL
    // =========================
    public String getPresignedUrl(String objectName) {
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucketName)
                            .object(objectName)
                            .expiry(7, TimeUnit.DAYS)
                            .build()
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate presigned URL", e);
        }
    }

    // =========================
    // DELETE OBJECT
    // =========================
    public void deleteObject(String objectName) {
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete object", e);
        }
    }

    // =========================
    // DOWNLOAD STREAM
    // =========================
    public InputStream downloadStream(String objectName) {
        try {
            GetObjectResponse response =
                    minioClient.getObject(
                            GetObjectArgs.builder()
                                    .bucket(bucketName)
                                    .object(objectName)
                                    .build()
                    );

            return response;

        } catch (Exception e) {
            throw new RuntimeException("Failed to download object", e);
        }
    }
}

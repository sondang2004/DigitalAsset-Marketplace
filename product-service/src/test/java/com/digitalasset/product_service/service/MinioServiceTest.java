package com.digitalasset.product_service.service;

import io.minio.*;
import io.minio.http.Method;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MinioServiceTest {

    @Mock private MinioClient minioClient;
    @InjectMocks private MinioService minioService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(minioService, "minioInternalUrl", "http://minio:9000");
        ReflectionTestUtils.setField(minioService, "minioExternalUrl", "http://localhost:9000");
        ReflectionTestUtils.setField(minioService, "region", "us-east-1");
    }

    @Test
    void uploadStreamToBucket_WithValidData_Success() throws Exception {
        String bucket = "test-bucket";
        String objectName = "test/object.txt";
        byte[] data = "hello".getBytes();
        InputStream stream = new ByteArrayInputStream(data);
        String contentType = "text/plain";

        // putObject trả về ObjectWriteResponse, không phải void
        ObjectWriteResponse mockResponse = mock(ObjectWriteResponse.class);
        when(minioClient.putObject(any(PutObjectArgs.class))).thenReturn(mockResponse);

        minioService.uploadStreamToBucket(bucket, stream, data.length, contentType, objectName);

        ArgumentCaptor<PutObjectArgs> captor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(minioClient).putObject(captor.capture());
        PutObjectArgs args = captor.getValue();
        assertThat(args.bucket()).isEqualTo(bucket);
        assertThat(args.object()).isEqualTo(objectName);
        assertThat(args.contentType()).isEqualTo(contentType);
    }

    @Test
    void uploadStreamToBucket_WithSizeMinusOne_UsesPartSize() throws Exception {
        String bucket = "test-bucket";
        String objectName = "large.dat";

        InputStream stream = mock(InputStream.class);

        ObjectWriteResponse mockResponse = mock(ObjectWriteResponse.class);
        when(minioClient.putObject(any(PutObjectArgs.class)))
                .thenReturn(mockResponse);

        minioService.uploadStreamToBucket(
                bucket,
                stream,
                -1,
                "application/octet-stream",
                objectName
        );

        ArgumentCaptor<PutObjectArgs> captor =
                ArgumentCaptor.forClass(PutObjectArgs.class);

        verify(minioClient).putObject(captor.capture());

        PutObjectArgs args = captor.getValue();

        assertThat(args.bucket()).isEqualTo(bucket);
        assertThat(args.object()).isEqualTo(objectName);
    }

    @Test
    void uploadStreamToBucket_ThrowsException_WhenMinioFails() throws Exception {
        when(minioClient.putObject(any(PutObjectArgs.class))).thenThrow(new RuntimeException("MinIO error"));
        InputStream stream = new ByteArrayInputStream("data".getBytes());

        assertThatThrownBy(() -> minioService.uploadStreamToBucket("bucket", stream, 4, "text/plain", "obj"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("MinIO upload failed");
    }

    @Test
    void getPresignedUrlFromBucket_WithExpiry_ReturnsExternalUrl() throws Exception {
        String bucket = "my-bucket";
        String object = "folder/file.jpg";
        long expiry = 1;
        TimeUnit unit = TimeUnit.HOURS;
        String internalUrl = "http://minio:9000/my-bucket/folder/file.jpg?X-Amz-...";
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn(internalUrl);

        String result = minioService.getPresignedUrlFromBucket(bucket, object, expiry, unit);

        assertThat(result).isEqualTo("http://localhost:9000/my-bucket/folder/file.jpg?X-Amz-...");
        ArgumentCaptor<GetPresignedObjectUrlArgs> captor = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(minioClient).getPresignedObjectUrl(captor.capture());
        GetPresignedObjectUrlArgs args = captor.getValue();
        assertThat(args.bucket()).isEqualTo(bucket);
        assertThat(args.object()).isEqualTo(object);
        assertThat(args.method()).isEqualTo(Method.GET);
        assertThat(args.expiry()).isEqualTo((int) unit.toSeconds(expiry));
    }

    @Test
    void getPresignedUrlFromBucket_WithoutExpiry_UsesDefault7Days() throws Exception {
        String bucket = "my-bucket";
        String object = "object";
        String internalUrl = "http://minio:9000/my-bucket/object?X-Amz-...";
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn(internalUrl);

        String result = minioService.getPresignedUrlFromBucket(bucket, object);
        assertThat(result).contains("localhost:9000");
        ArgumentCaptor<GetPresignedObjectUrlArgs> captor = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(minioClient).getPresignedObjectUrl(captor.capture());
        assertThat(captor.getValue().expiry()).isEqualTo((int) TimeUnit.DAYS.toSeconds(7));
    }

    @Test
    void getPresignedUrlFromBucket_ThrowsException_WhenMinioFails() throws Exception {
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenThrow(new RuntimeException("error"));
        assertThatThrownBy(() -> minioService.getPresignedUrlFromBucket("my-bucket", "object"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to generate presigned URL");
    }

    @Test
    void getPublicUrlFromBucket_ReturnsFormattedString() {
        String url = minioService.getPublicUrlFromBucket("preview", "image.jpg");
        assertThat(url).isEqualTo("http://localhost:9000/preview/image.jpg");
    }

    @Test
    void deleteObjectFromBucket_Success() throws Exception {
        doNothing().when(minioClient).removeObject(any(RemoveObjectArgs.class));
        minioService.deleteObjectFromBucket("test-bucket", "key");
        verify(minioClient).removeObject(argThat(args ->
                args.bucket().equals("test-bucket") && args.object().equals("key")));
    }

    @Test
    void deleteObjectFromBucket_ThrowsException_WhenMinioFails() throws Exception {
        doThrow(new RuntimeException("delete failed")).when(minioClient).removeObject(any(RemoveObjectArgs.class));
        assertThatThrownBy(() -> minioService.deleteObjectFromBucket("test-bucket", "key"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to delete object");
    }

    @Test
    void downloadStreamFromBucket_Success() throws Exception {
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(response);
        InputStream stream = minioService.downloadStreamFromBucket("test-bucket", "key");
        assertThat(stream).isSameAs(response);
    }

    @Test
    void downloadStreamFromBucket_ThrowsException() throws Exception {
        when(minioClient.getObject(any(GetObjectArgs.class))).thenThrow(new RuntimeException("download error"));
        assertThatThrownBy(() -> minioService.downloadStreamFromBucket("test-bucket", "key"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Failed to download object");
    }
}
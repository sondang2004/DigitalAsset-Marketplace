package com.digitalasset.product_service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import net.coobird.thumbnailator.geometry.Positions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileProcessingService {

    private final MinioService minioService;

    @Value("${minio.preview-bucket}")
    private String previewBucket;

    private static final int RESIZE_WIDTH = 300;
    private static final int RESIZE_HEIGHT = 300;
    private static final String WATERMARK_TEXT = "© products";

    public String generateAndUploadThumbnail(File originalFile, String objectKey, String contentType)
            throws IOException {

        if (!isSupportedImageFormat(contentType)) {
            log.warn("Skipping thumbnail generation for unsupported content type: {}", contentType);
            return null;
        }

        log.info("Generating thumbnail for {}", objectKey);

        ByteArrayOutputStream os = new ByteArrayOutputStream();
        Thumbnails.of(originalFile)
                .size(RESIZE_WIDTH, RESIZE_HEIGHT)
                .outputFormat(getFormatName(originalFile.getName()))
                .toOutputStream(os);

        byte[] thumbnailBytes = os.toByteArray();
        String thumbnailKey = "resized_" + objectKey.substring(objectKey.lastIndexOf("/") + 1);

        try (InputStream is = new ByteArrayInputStream(thumbnailBytes)) {
            minioService.uploadStreamToBucket(previewBucket, is, thumbnailBytes.length, contentType, thumbnailKey);
        }

        return minioService.getPresignedUrlFromBucket(previewBucket, thumbnailKey);
    }

    public String generateAndUploadWatermark(File originalFile, String objectKey, String contentType)
            throws IOException {

        if (!isSupportedImageFormat(contentType)) {
            log.warn("Skipping watermark generation for unsupported content type: {}", contentType);
            return null;
        }

        log.info("Generating watermarked image for {}", objectKey);

        // Create a simple text watermark image
        BufferedImage watermarkImage = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2d = watermarkImage.createGraphics();
        g2d.setColor(new java.awt.Color(128, 128, 128, 128));
        g2d.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 30));
        g2d.drawString(WATERMARK_TEXT, 10, 50);
        g2d.dispose();

        ByteArrayOutputStream os = new ByteArrayOutputStream();
        Thumbnails.of(originalFile)
                .scale(1.0) // Keep original scale
                .watermark(Positions.CENTER, watermarkImage, 0.5f)
                .outputFormat(getFormatName(originalFile.getName()))
                .toOutputStream(os);

        byte[] watermarkBytes = os.toByteArray();
        String watermarkKey = "watermark_" + objectKey.substring(objectKey.lastIndexOf("/") + 1);

        try (InputStream is = new ByteArrayInputStream(watermarkBytes)) {
            minioService.uploadStreamToBucket(previewBucket, is, watermarkBytes.length, contentType, watermarkKey);
        }

        return minioService.getPresignedUrlFromBucket(previewBucket, watermarkKey);
    }

    public String getFormatName(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "png"; // fallback
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }

    private boolean isSupportedImageFormat(String contentType) {
        if (contentType == null)
            return false;
        String lowerCaseType = contentType.toLowerCase();
        return lowerCaseType.equals("image/jpeg") || lowerCaseType.equals("image/png");
    }
}

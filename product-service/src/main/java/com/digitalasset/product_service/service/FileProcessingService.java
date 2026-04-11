package com.digitalasset.product_service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import net.coobird.thumbnailator.geometry.Positions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileProcessingService {

    private final MinioService minioService;

    @Value("${minio.preview-bucket}")
    private String previewBucket;

    // ⭐ THÊM DÒNG NÀY - Đường dẫn FFmpeg cho Windows
    @Value("${ffmpeg.path:ffmpeg}")
    private String ffmpegPath;

    @Value("${ffmpeg.timeout:60}")
    private int ffmpegTimeout;

    private static final int RESIZE_WIDTH = 300;
    private static final int RESIZE_HEIGHT = 300;
    private static final String WATERMARK_TEXT = "© products";

    // ============ PHẦN 1: XỬ LÝ ẢNH (GIỮ NGUYÊN) ============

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

        // Tạo watermark image
        BufferedImage watermarkImage = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2d = watermarkImage.createGraphics();
        g2d.setColor(new java.awt.Color(128, 128, 128, 128));
        g2d.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 30));
        g2d.drawString(WATERMARK_TEXT, 10, 50);
        g2d.dispose();

        ByteArrayOutputStream os = new ByteArrayOutputStream();
        Thumbnails.of(originalFile)
                .scale(1.0)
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

    // ============ PHẦN 2: XỬ LÝ VIDEO CHO WINDOWS ============

    /**
     * Kiểm tra FFmpeg có sẵn trên hệ thống không
     */
    public boolean isFfmpegAvailable() {
        try {
            ProcessBuilder pb = new ProcessBuilder(ffmpegPath, "-version");
            pb.redirectErrorStream(true);
            Process process = pb.start();
            boolean finished = process.waitFor(5, TimeUnit.SECONDS);
            if (finished) {
                int exitCode = process.exitValue();
                log.info("FFmpeg available at: {}, exit code: {}", ffmpegPath, exitCode);
                return exitCode == 0;
            }
            return false;
        } catch (Exception e) {
            log.warn("FFmpeg not available at path: {} - Error: {}", ffmpegPath, e.getMessage());
            return false;
        }
    }

    /**
     * Tạo thumbnail từ video (lấy frame đầu tiên) - Hỗ trợ Windows
     */
    public String generateVideoThumbnail(File videoFile, String objectKey, String contentType) {
        if (!contentType.startsWith("video/")) {
            log.warn("Not a video file, skipping thumbnail: {}", contentType);
            return null;
        }

        log.info("🎬 Generating video thumbnail for {} using ffmpeg at: {}", objectKey, ffmpegPath);

        // Tạo tên file thumbnail (đổi đuôi thành .jpg)
        String thumbnailKey = "thumbnail_" + objectKey.substring(objectKey.lastIndexOf("/") + 1);
        if (thumbnailKey.contains(".")) {
            thumbnailKey = thumbnailKey.substring(0, thumbnailKey.lastIndexOf(".")) + ".jpg";
        } else {
            thumbnailKey = thumbnailKey + ".jpg";
        }

        // Đường dẫn file tạm trên Windows (dùng \\)
        String thumbnailPath = System.getProperty("java.io.tmpdir") + "\\" + thumbnailKey;

        try {
            // Câu lệnh ffmpeg cho Windows
            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegPath,
                    "-i", videoFile.getAbsolutePath(),
                    "-ss", "00:00:01",
                    "-vframes", "1",
                    "-vf", "scale=" + RESIZE_WIDTH + ":" + RESIZE_HEIGHT,
                    "-y",
                    thumbnailPath
            );

            pb.redirectErrorStream(true);
            log.debug("Running command: {}", String.join(" ", pb.command()));

            Process process = pb.start();

            // Đọc output để tránh treo process
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.debug("FFmpeg: {}", line);
                }
            }

            boolean finished = process.waitFor(ffmpegTimeout, TimeUnit.SECONDS);
            int exitCode = finished ? process.exitValue() : -1;

            if (exitCode == 0) {
                File thumbnailFile = new File(thumbnailPath);
                if (thumbnailFile.exists() && thumbnailFile.length() > 0) {
                    // Upload lên MinIO
                    try (InputStream is = new FileInputStream(thumbnailFile)) {
                        minioService.uploadStreamToBucket(
                                previewBucket,
                                is,
                                thumbnailFile.length(),
                                "image/jpeg",
                                thumbnailKey
                        );
                    }
                    String url = minioService.getPresignedUrlFromBucket(previewBucket, thumbnailKey);
                    thumbnailFile.delete();
                    log.info("✅ Video thumbnail uploaded: {}", url);
                    return url;
                } else {
                    log.error("Thumbnail file not created: {}", thumbnailPath);
                }
            } else {
                log.error("❌ FFmpeg exited with code {} for video", exitCode);
            }
        } catch (IOException e) {
            log.error("IO Error generating video thumbnail: {}", e.getMessage());
        } catch (InterruptedException e) {
            log.error("Interrupted while generating video thumbnail");
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Failed to generate video thumbnail for: {}", objectKey, e);
        }

        return null;
    }

    /**
     * Tạo watermark cho video - Hỗ trợ Windows
     */
    public String generateAndUploadWatermarkForVideo(File videoFile, String objectKey, String contentType) {
        if (!contentType.startsWith("video/")) {
            log.warn("Not a video file, skipping watermark: {}", contentType);
            return null;
        }

        log.info("🎬 Generating watermarked video for {}", objectKey);

        String watermarkedKey = "watermarked_" + objectKey.substring(objectKey.lastIndexOf("/") + 1);
        String watermarkedPath = System.getProperty("java.io.tmpdir") + "\\" + watermarkedKey;

        try {
            // Câu lệnh ffmpeg để thêm watermark text
            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegPath,
                    "-i", videoFile.getAbsolutePath(),
                    "-vf", "drawtext=text='" + WATERMARK_TEXT + "':fontcolor=white:fontsize=24:box=1:boxcolor=black@0.5:x=w-tw-10:y=h-th-10",
                    "-codec:a", "copy",
                    "-y",
                    watermarkedPath
            );

            pb.redirectErrorStream(true);
            log.debug("Running command: {}", String.join(" ", pb.command()));

            Process process = pb.start();

            // Đọc output
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.debug("FFmpeg watermark: {}", line);
                }
            }

            boolean finished = process.waitFor(ffmpegTimeout, TimeUnit.SECONDS);
            int exitCode = finished ? process.exitValue() : -1;

            if (exitCode == 0) {
                File watermarkedFile = new File(watermarkedPath);
                if (watermarkedFile.exists() && watermarkedFile.length() > 0) {
                    try (InputStream is = new FileInputStream(watermarkedFile)) {
                        minioService.uploadStreamToBucket(
                                previewBucket,
                                is,
                                watermarkedFile.length(),
                                contentType,
                                watermarkedKey
                        );
                    }
                    String url = minioService.getPresignedUrlFromBucket(previewBucket, watermarkedKey);
                    watermarkedFile.delete();
                    log.info("✅ Watermarked video uploaded: {}", url);
                    return url;
                } else {
                    log.error("Watermarked video not created: {}", watermarkedPath);
                }
            } else {
                log.error("❌ FFmpeg watermark exit code {}", exitCode);
            }
        } catch (Exception e) {
            log.error("Failed to generate watermarked video for: {}", objectKey, e);
        }

        return null;
    }

    // ============ PHẦN 3: HÀM TIỆN ÍCH ============

    public String getFormatName(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "png";
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }

    private boolean isSupportedImageFormat(String contentType) {
        if (contentType == null) return false;
        String lowerCaseType = contentType.toLowerCase();
        return lowerCaseType.equals("image/jpeg") || lowerCaseType.equals("image/png");
    }
}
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileProcessingService {

    private final MinioService minioService;

    @Value("${minio.preview-bucket}")
    private String previewBucket;

    @Value("${ffmpeg.path:ffmpeg}")
    private String ffmpegPath;

    @Value("${ffmpeg.timeout:60}")
    private int ffmpegTimeout;

    private static final int RESIZE_WIDTH = 300;
    private static final int RESIZE_HEIGHT = 300;
    private static final String WATERMARK_TEXT = "© Enfhess";

    // ============ PHẦN 1: XỬ LÝ ẢNH ============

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
     * Tạo thumbnail từ video (lấy frame đầu tiên)
     */
    public String generateVideoThumbnail(File videoFile, String objectKey, String contentType) {
        if (!contentType.startsWith("video/")) {
            log.warn("Not a video file, skipping thumbnail: {}", contentType);
            return null;
        }

        log.info("Generating video thumbnail for {} using ffmpeg at: {}", objectKey, ffmpegPath);

        try {
            // Tạo file tạm cho thumbnail
            Path tempDir = Files.createTempDirectory("thumb_");
            String thumbnailKey = "thumbnail_" + objectKey.substring(objectKey.lastIndexOf("/") + 1);
            if (thumbnailKey.contains(".")) {
                thumbnailKey = thumbnailKey.substring(0, thumbnailKey.lastIndexOf(".")) + ".jpg";
            } else {
                thumbnailKey = thumbnailKey + ".jpg";
            }
            Path thumbnailPath = tempDir.resolve(thumbnailKey);

            // Lệnh ffmpeg (dùng path tuyệt đối)
            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegPath,
                    "-i", videoFile.getAbsolutePath(),
                    "-ss", "00:00:01",
                    "-vframes", "1",
                    "-vf", "scale=" + RESIZE_WIDTH + ":" + RESIZE_HEIGHT,
                    "-y",
                    thumbnailPath.toString()
            );

            pb.redirectErrorStream(false); // để đọc riêng stderr
            log.debug("Running command: {}", String.join(" ", pb.command()));

            Process process = pb.start();
            // Đọc stderr để lấy log lỗi
            StringBuilder stderr = new StringBuilder();
            try (BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                String line;
                while ((line = errorReader.readLine()) != null) {
                    stderr.append(line).append("\n");
                    log.error("FFmpeg stderr: {}", line);
                }
            }
            // Đọc stdout (nếu có)
            try (BufferedReader outReader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = outReader.readLine()) != null) {
                    log.debug("FFmpeg stdout: {}", line);
                }
            }

            boolean finished = process.waitFor(ffmpegTimeout, TimeUnit.SECONDS);
            int exitCode = finished ? process.exitValue() : -1;

            if (exitCode == 0 && Files.exists(thumbnailPath) && Files.size(thumbnailPath) > 0) {
                // Upload thumbnail lên MinIO
                try (InputStream is = Files.newInputStream(thumbnailPath)) {
                    minioService.uploadStreamToBucket(
                            previewBucket,
                            is,
                            Files.size(thumbnailPath),
                            "image/jpeg",
                            thumbnailKey
                    );
                }
                String url = minioService.getPresignedUrlFromBucket(previewBucket, thumbnailKey);
                // Dọn dẹp
                Files.deleteIfExists(thumbnailPath);
                Files.deleteIfExists(tempDir);
                log.info("Video thumbnail uploaded: {}", url);
                return url;
            } else {
                log.error("FFmpeg failed with exit code {}. stderr: {}", exitCode, stderr);
            }
        } catch (Exception e) {
            log.error("Failed to generate video thumbnail for: {}", objectKey, e);
        }
        return null;
    }

    /**
     * Tạo watermark cho video
     */
    public String generateAndUploadWatermarkForVideo(File videoFile, String objectKey, String contentType) {
        if (!contentType.startsWith("video/")) {
            log.warn("Not a video file, skipping watermark: {}", contentType);
            return null;
        }

        log.info("Generating watermarked video for {}", objectKey);

        try {
            Path tempDir = Files.createTempDirectory("watermark_");
            String watermarkedKey = "watermarked_" + objectKey.substring(objectKey.lastIndexOf("/") + 1);
            Path watermarkedPath = tempDir.resolve(watermarkedKey);

            String fontPath = findSystemFont();
            String drawtextFilter;
            if (fontPath != null) {
                drawtextFilter = String.format(
                        "drawtext=text='%s':fontfile='%s':fontcolor=white@0.6:fontsize=h/10:x=(w-text_w)/2:y=(h-text_h)/2",
                        WATERMARK_TEXT, fontPath);
            } else {
                drawtextFilter = String.format(
                        "drawtext=text='%s':fontcolor=white@0.6:fontsize=h/10:x=(w-text_w)/2:y=(h-text_h)/2",
                        WATERMARK_TEXT);
            }

            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegPath,
                    "-i", videoFile.getAbsolutePath(),
                    "-vf", drawtextFilter,
                    "-codec:a", "copy",
                    "-y",
                    watermarkedPath.toString()
            );

            pb.redirectErrorStream(false);
            log.debug("Running command: {}", String.join(" ", pb.command()));

            Process process = pb.start();
            StringBuilder stderr = new StringBuilder();
            try (BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                String line;
                while ((line = errorReader.readLine()) != null) {
                    stderr.append(line).append("\n");
                    log.error("FFmpeg stderr: {}", line);
                }
            }
            try (BufferedReader outReader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = outReader.readLine()) != null) {
                    log.debug("FFmpeg stdout: {}", line);
                }
            }

            boolean finished = process.waitFor(ffmpegTimeout, TimeUnit.SECONDS);
            int exitCode = finished ? process.exitValue() : -1;

            if (exitCode == 0 && Files.exists(watermarkedPath) && Files.size(watermarkedPath) > 0) {
                try (InputStream is = Files.newInputStream(watermarkedPath)) {
                    minioService.uploadStreamToBucket(
                            previewBucket,
                            is,
                            Files.size(watermarkedPath),
                            contentType,
                            watermarkedKey
                    );
                }
                String url = minioService.getPresignedUrlFromBucket(previewBucket, watermarkedKey);
                // Dọn dẹp
                Files.deleteIfExists(watermarkedPath);
                Files.deleteIfExists(tempDir);
                log.info("Watermarked video uploaded: {}", url);
                return url;
            } else {
                log.error("FFmpeg watermark failed with exit code {}. stderr: {}", exitCode, stderr);
            }
        } catch (Exception e) {
            log.error("Failed to generate watermarked video for: {}", objectKey, e);
        }
        return null;
    }

    private String findSystemFont() {
        String[] candidates = {
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                "/usr/share/fonts/truetype/freefont/FreeSans.ttf",
                "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf"
        };
        for (String path : candidates) {
            if (new File(path).exists()) {
                log.info("Found font: {}", path);
                return path;
            }
        }
        log.warn("No suitable font found, will use default font (may fail)");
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
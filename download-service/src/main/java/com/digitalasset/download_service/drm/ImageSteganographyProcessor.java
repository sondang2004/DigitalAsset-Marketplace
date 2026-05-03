package com.digitalasset.download_service.drm;

import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;

@Component
public class ImageSteganographyProcessor implements WatermarkProcessor {

    @Override
    public boolean supports(String mimeType) {
        // Hỗ trợ PNG và JPEG
        return mimeType != null && (mimeType.equals("image/png") || mimeType.equals("image/jpeg"));
    }

    @Override
    public InputStream process(InputStream input, String fingerprintPayload) throws Exception {
        // Đọc ảnh
        BufferedImage image = ImageIO.read(input);
        if (image == null) {
            throw new IllegalArgumentException("Cannot decode image stream");
        }

        byte[] payloadBytes = fingerprintPayload.getBytes(StandardCharsets.UTF_8);
        int payloadLen = payloadBytes.length;
        if (payloadLen == 0) {
            return input;
        }

        int width = image.getWidth();
        int height = image.getHeight();
        long totalPixels = (long) width * height;
        // Cần 32 bit cho length (4 byte) + payload bits
        long requiredBits = 32L + payloadLen * 8L;
        if (totalPixels < requiredBits) {
            throw new IllegalArgumentException("Image too small to embed watermark.");
        }

        // 1. Ghi độ dài payload (4 bytes, 32 bit) vào 32 pixel đầu
        for (int i = 0; i < 32; i++) {
            int bit = (payloadLen >> (31 - i)) & 1;
            int x = i % width;
            int y = i / width;
            int rgb = image.getRGB(x, y);
            int blue = rgb & 0xFF;
            blue = (blue & 0xFE) | bit;
            image.setRGB(x, y, (rgb & 0xFFFF00) | blue);
        }

        // 2. Ghi payload bits
        int bitIndex = 0;
        int pixelIndex = 32;
        for (byte b : payloadBytes) {
            for (int i = 7; i >= 0; i--) {
                int bit = (b >> i) & 1;
                int x = pixelIndex % width;
                int y = pixelIndex / width;
                if (y >= height) break;
                int rgb = image.getRGB(x, y);
                int blue = rgb & 0xFF;
                blue = (blue & 0xFE) | bit;
                image.setRGB(x, y, (rgb & 0xFFFF00) | blue);
                pixelIndex++;
            }
        }

        // Ghi ảnh dưới dạng PNG (giữ nguyên LSB)
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "png", baos);
        return new ByteArrayInputStream(baos.toByteArray());
    }
}
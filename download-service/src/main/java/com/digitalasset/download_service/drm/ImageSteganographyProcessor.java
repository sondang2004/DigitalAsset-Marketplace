package com.digitalasset.download_service.drm;

import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Component
public class ImageSteganographyProcessor implements WatermarkProcessor {

    @Override
    public boolean supports(String mimeType) {
        return mimeType != null && mimeType.startsWith("image/") && !mimeType.equalsIgnoreCase("image/jpeg");
    }

    @Override
    public InputStream process(InputStream input, String fingerprintPayload) throws Exception {
        // Đọc toàn bộ input stream thành byte array
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[8192];
        int nRead;
        while ((nRead = input.read(data)) != -1) {
            buffer.write(data, 0, nRead);
        }
        byte[] imageBytes = buffer.toByteArray();

        // Tạo ByteArrayInputStream mới để ImageIO có thể đọc
        ByteArrayInputStream bais = new ByteArrayInputStream(imageBytes);
        BufferedImage image = ImageIO.read(bais);
        if (image == null) {
            // Nếu vẫn không đọc được, ném ngoại lệ rõ ràng
            throw new IllegalArgumentException("Cannot decode image stream. Possibly corrupted or not an image.");
        }

        // Tạo payload với marker kết thúc
        byte[] payloadBytes = (fingerprintPayload + "||EOF").getBytes(StandardCharsets.UTF_8);
        int payloadIndex = 0;
        int bitIndex = 0;

        outerLoop:
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (payloadIndex >= payloadBytes.length) break outerLoop;

                int pixel = image.getRGB(x, y);
                int blue = pixel & 0xff;
                int bit = (payloadBytes[payloadIndex] >> bitIndex) & 1;
                blue = (blue & 0xfe) | bit;
                pixel = (pixel & 0xffffff00) | blue;
                image.setRGB(x, y, pixel);

                bitIndex++;
                if (bitIndex == 8) {
                    bitIndex = 0;
                    payloadIndex++;
                }
            }
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "png", baos);
        return new ByteArrayInputStream(baos.toByteArray());
    }
}
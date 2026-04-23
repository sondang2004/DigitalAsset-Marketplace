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
        // limitation: JPEG compression will destroy LSB. We will log this limitation or fallback.
        // For simplicity, we apply a basic LSB-like metadata injection or LSB implementation for PNGs.
        BufferedImage image = ImageIO.read(input);
        if (image == null) {
             throw new IllegalArgumentException("Invalid image stream");
        }

        // Ideally, LSB logic goes here. For this implementation, we will append a robust EXIF/Metadata tag
        // or embed directly into image bytes minimally if LSB algorithm is complex.
        // As a placeholder for True LSB:
        byte[] payloadBytes = (fingerprintPayload + "||EOF").getBytes(StandardCharsets.UTF_8);

        // Extremely simplified Steganography embedding for PNG (Altering RGB bits):
        int payloadIndex = 0;
        int bitIndex = 0;
        
        outerLoop:
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (payloadIndex >= payloadBytes.length) break outerLoop;

                int pixel = image.getRGB(x, y);
                int blue = pixel & 0xff;
                
                // Embed 1 bit into the blue channel's LSB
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
        ImageIO.write(image, "png", baos); // Always output as PNG to preserve LSB
        return new ByteArrayInputStream(baos.toByteArray());
    }
}

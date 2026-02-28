package com.digitalasset.product_service.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

@Service
@Slf4j
public class ImageProcessingService {

    private static final String WATERMARK_TEXT = "© products";
    private static final int RESIZE_WIDTH = 300;
    private static final int RESIZE_HEIGHT = 300;

    /**
     * Adds a watermark to the image.
     */
    public InputStream addWatermark(InputStream imageStream, String formatName) throws IOException {
        BufferedImage originalImage = ImageIO.read(imageStream);
        if (originalImage == null) {
            throw new IllegalArgumentException("Invalid image stream");
        }

        // Determine image type. If image has alpha channel, keep it; otherwise use RGB
        int type = originalImage.getType() == 0 ? BufferedImage.TYPE_INT_ARGB : originalImage.getType();
        BufferedImage watermarkedImage = new BufferedImage(originalImage.getWidth(), originalImage.getHeight(), type);

        Graphics2D g2d = watermarkedImage.createGraphics();
        g2d.drawImage(originalImage, 0, 0, null);

        // Apply Watermark Settings
        AlphaComposite alphaChannel = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.4f);
        g2d.setComposite(alphaChannel);
        g2d.setColor(Color.GRAY);
        g2d.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));

        FontMetrics fontMetrics = g2d.getFontMetrics();
        int x = (watermarkedImage.getWidth() - fontMetrics.stringWidth(WATERMARK_TEXT)) / 2;
        int y = (watermarkedImage.getHeight() / 2) + (fontMetrics.getAscent() / 4);

        g2d.drawString(WATERMARK_TEXT, x, y);
        g2d.dispose();

        return convertToInputStream(watermarkedImage, formatName);
    }

    /**
     * Resizes the image to 300x300.
     */
    public InputStream resizeImage(InputStream imageStream, String formatName) throws IOException {
        BufferedImage originalImage = ImageIO.read(imageStream);
        if (originalImage == null) {
            throw new IllegalArgumentException("Invalid image stream");
        }

        int type = originalImage.getType() == 0 ? BufferedImage.TYPE_INT_ARGB : originalImage.getType();
        BufferedImage resizedImage = new BufferedImage(RESIZE_WIDTH, RESIZE_HEIGHT, type);

        Graphics2D g2d = resizedImage.createGraphics();
        // Use Bilinear interpolation for better quality resizing
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.drawImage(originalImage, 0, 0, RESIZE_WIDTH, RESIZE_HEIGHT, null);
        g2d.dispose();

        return convertToInputStream(resizedImage, formatName);
    }

    /**
     * Helper method to convert BufferedImage back to InputStream.
     */
    private InputStream convertToInputStream(BufferedImage image, String formatName) throws IOException {
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        ImageIO.write(image, formatName != null ? formatName : "png", os);
        return new ByteArrayInputStream(os.toByteArray());
    }

    /**
     * Extracts format name from the filename.
     */
    public String getFormatName(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "png"; // fallback
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }
}

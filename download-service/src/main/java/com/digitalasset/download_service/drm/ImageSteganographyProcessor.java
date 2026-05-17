package com.digitalasset.download_service.drm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

@Slf4j
@Component
public class ImageSteganographyProcessor implements WatermarkProcessor {

    private static final int DCT_BLOCK_SIZE = 8;
    private static final int FORENSIC_ID_BYTES = 16;
    private static final int FORENSIC_ID_HEX_LENGTH = FORENSIC_ID_BYTES * 2;
    private static final int CHECKSUM_BYTES = 4;
    private static final int DCT_PAYLOAD_BYTES = FORENSIC_ID_BYTES + CHECKSUM_BYTES;
    private static final int DCT_PAYLOAD_BITS = DCT_PAYLOAD_BYTES * 8;
    private static final int DCT_C1_U = 2;
    private static final int DCT_C1_V = 3;
    private static final int DCT_C2_U = 3;
    private static final int DCT_C2_V = 2;
    private static final double DCT_THRESHOLD = 72.0;
    private static final double MIN_TEXTURE_VARIANCE = 18.0;
    private static final int[] EXTRACTION_LONG_EDGES = {2048, 1600, 1440, 1280, 1080, 1024, 768, 720};

    @Override
    public boolean supports(String mimeType) {
        return mimeType != null && (mimeType.equals("image/png") || mimeType.equals("image/jpeg"));
    }

    @Override
    public InputStream process(InputStream input, String fingerprintPayload) throws Exception {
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
        long requiredBits = 32L + payloadLen * 8L;
        if (totalPixels < requiredBits) {
            throw new IllegalArgumentException("Image too small to embed watermark.");
        }

        embedLsbPayload(image, payloadBytes);

        try {
            String forensicId = generateForensicId(fingerprintPayload);
            embedDctWatermark(image, forensicId);
        } catch (Exception e) {
            log.warn("DCT watermark embedding failed; returning LSB-only image", e);
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "png", baos);
        return new ByteArrayInputStream(baos.toByteArray());
    }

    private void embedLsbPayload(BufferedImage image, byte[] payloadBytes) {
        int width = image.getWidth();
        int payloadLen = payloadBytes.length;

        for (int i = 0; i < 32; i++) {
            int bit = (payloadLen >> (31 - i)) & 1;
            int x = i % width;
            int y = i / width;
            int rgb = image.getRGB(x, y);
            int blue = rgb & 0xFF;
            blue = (blue & 0xFE) | bit;
            image.setRGB(x, y, (rgb & 0xFFFFFF00) | blue);
        }

        int pixelIndex = 32;
        for (byte b : payloadBytes) {
            for (int i = 7; i >= 0; i--) {
                int bit = (b >> i) & 1;
                int x = pixelIndex % width;
                int y = pixelIndex / width;
                int rgb = image.getRGB(x, y);
                int blue = rgb & 0xFF;
                blue = (blue & 0xFE) | bit;
                image.setRGB(x, y, (rgb & 0xFFFFFF00) | blue);
                pixelIndex++;
            }
        }
    }

    private String generateForensicId(String encryptedPayload) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(encryptedPayload.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(FORENSIC_ID_HEX_LENGTH);
        for (int i = 0; i < FORENSIC_ID_BYTES; i++) {
            sb.append(String.format("%02x", hash[i]));
        }
        return sb.toString();
    }

    private void embedDctWatermark(BufferedImage image, String forensicId) {
        int[] bits = buildWatermarkBits(forensicId);
        List<int[]> blocks = selectDctBlocks(image, true);
        if (blocks.size() < bits.length) {
            List<int[]> fallbackBlocks = selectDctBlocks(image, false);
            if (fallbackBlocks.size() < bits.length) {
                log.warn("Image too small for DCT watermark: availableBlocks={}, requiredBits={}", fallbackBlocks.size(), bits.length);
                return;
            }
            blocks = fallbackBlocks;
        }

        for (int i = 0; i < blocks.size(); i++) {
            int[] block = blocks.get(i);
            embedBitInBlock(image, block[0], block[1], bits[i % bits.length]);
        }
    }

    static String extractDctForensicId(BufferedImage image) {
        String forensicId = extractDctForensicIdFromSingleScale(image, true);
        if (forensicId != null) {
            return forensicId;
        }

        forensicId = extractDctForensicIdFromSingleScale(image, false);
        if (forensicId != null) {
            return forensicId;
        }

        for (int longEdge : EXTRACTION_LONG_EDGES) {
            BufferedImage scaled = resizeToLongEdge(image, longEdge);
            if (scaled == image) {
                continue;
            }
            forensicId = extractDctForensicIdFromSingleScale(scaled, true);
            if (forensicId != null) {
                return forensicId;
            }
            forensicId = extractDctForensicIdFromSingleScale(scaled, false);
            if (forensicId != null) {
                return forensicId;
            }
        }
        return null;
    }

    private static String extractDctForensicIdFromSingleScale(BufferedImage image, boolean requireTexture) {
        List<int[]> blocks = selectDctBlocks(image, requireTexture);
        if (blocks.size() < DCT_PAYLOAD_BITS) {
            return null;
        }

        int repetitions = blocks.size() / DCT_PAYLOAD_BITS;
        int[][] observed = new int[DCT_PAYLOAD_BITS][repetitions];
        for (int rep = 0; rep < repetitions; rep++) {
            for (int bitIndex = 0; bitIndex < DCT_PAYLOAD_BITS; bitIndex++) {
                int[] block = blocks.get(rep * DCT_PAYLOAD_BITS + bitIndex);
                observed[bitIndex][rep] = extractBitFromBlock(image, block[0], block[1]);
            }
        }

        int[] votedBits = majorityVote(observed);
        byte[] payload = bitsToBytes(votedBits);
        if (payload.length != DCT_PAYLOAD_BYTES) {
            return null;
        }

        byte[] idBytes = new byte[FORENSIC_ID_BYTES];
        System.arraycopy(payload, 0, idBytes, 0, idBytes.length);
        String forensicId = bytesToHex(idBytes);

        byte[] checksumBytes = new byte[CHECKSUM_BYTES];
        System.arraycopy(payload, FORENSIC_ID_BYTES, checksumBytes, 0, CHECKSUM_BYTES);
        long embeddedCrc = Integer.toUnsignedLong(ByteBuffer.wrap(checksumBytes).getInt());
        return crc32(forensicId) == embeddedCrc ? forensicId : null;
    }

    private static int[] buildWatermarkBits(String forensicId) {
        if (forensicId == null || !forensicId.matches("[0-9a-f]{32}")) {
            throw new IllegalArgumentException("Invalid forensicId");
        }

        byte[] idBytes = hexToBytes(forensicId);
        byte[] checksum = ByteBuffer.allocate(CHECKSUM_BYTES)
                .putInt((int) crc32(forensicId))
                .array();
        byte[] payload = new byte[DCT_PAYLOAD_BYTES];
        System.arraycopy(idBytes, 0, payload, 0, idBytes.length);
        System.arraycopy(checksum, 0, payload, idBytes.length, checksum.length);

        int[] bits = new int[payload.length * 8];
        int index = 0;
        for (byte b : payload) {
            for (int i = 7; i >= 0; i--) {
                bits[index++] = (b >> i) & 1;
            }
        }
        return bits;
    }

    private static int[] majorityVote(int[][] observed) {
        int[] result = new int[observed.length];
        for (int i = 0; i < observed.length; i++) {
            int ones = 0;
            for (int bit : observed[i]) {
                ones += bit;
            }
            result[i] = ones * 2 >= observed[i].length ? 1 : 0;
        }
        return result;
    }

    private static List<int[]> selectDctBlocks(BufferedImage image, boolean requireTexture) {
        int width = image.getWidth();
        int height = image.getHeight();
        Map<Long, int[]> uniqueBlocks = new LinkedHashMap<>();
        double[][] regions = {
                {0.20, 0.20, 0.80, 0.80}, // center
                {0.20, 0.12, 0.80, 0.42}, // upper-middle
                {0.20, 0.58, 0.80, 0.88}, // lower-middle
                {0.12, 0.25, 0.42, 0.75}, // left-middle
                {0.58, 0.25, 0.88, 0.75}  // right-middle
        };

        for (double[] region : regions) {
            int startX = alignToBlock((int) Math.round(width * region[0]));
            int startY = alignToBlock((int) Math.round(height * region[1]));
            int endX = alignToBlock((int) Math.round(width * region[2]) - DCT_BLOCK_SIZE);
            int endY = alignToBlock((int) Math.round(height * region[3]) - DCT_BLOCK_SIZE);

            for (int y = startY; y <= endY; y += DCT_BLOCK_SIZE) {
                for (int x = startX; x <= endX; x += DCT_BLOCK_SIZE) {
                    if (x < 0 || y < 0 || x + DCT_BLOCK_SIZE > width || y + DCT_BLOCK_SIZE > height) {
                        continue;
                    }
                    if (requireTexture && luminanceVariance(image, x, y) < MIN_TEXTURE_VARIANCE) {
                        continue;
                    }
                    long key = (((long) x) << 32) | (y & 0xFFFFFFFFL);
                    uniqueBlocks.putIfAbsent(key, new int[]{x, y});
                }
            }
        }

        return new ArrayList<>(uniqueBlocks.values());
    }

    private static int alignToBlock(int value) {
        return Math.max(0, (value / DCT_BLOCK_SIZE) * DCT_BLOCK_SIZE);
    }

    private static void embedBitInBlock(BufferedImage image, int startX, int startY, int bit) {
        double[][] luminance = readLuminanceBlock(image, startX, startY);
        double[][] coefficients = dct8x8(luminance);

        double c1 = coefficients[DCT_C1_U][DCT_C1_V];
        double c2 = coefficients[DCT_C2_U][DCT_C2_V];
        if (bit == 1 && c1 <= c2 + DCT_THRESHOLD) {
            double midpoint = (c1 + c2) / 2.0;
            coefficients[DCT_C1_U][DCT_C1_V] = midpoint + DCT_THRESHOLD / 2.0;
            coefficients[DCT_C2_U][DCT_C2_V] = midpoint - DCT_THRESHOLD / 2.0;
        } else if (bit == 0 && c2 <= c1 + DCT_THRESHOLD) {
            double midpoint = (c1 + c2) / 2.0;
            coefficients[DCT_C1_U][DCT_C1_V] = midpoint - DCT_THRESHOLD / 2.0;
            coefficients[DCT_C2_U][DCT_C2_V] = midpoint + DCT_THRESHOLD / 2.0;
        }

        double[][] updated = idct8x8(coefficients);
        writeLuminanceDeltaBlock(image, startX, startY, luminance, updated);
    }

    private static int extractBitFromBlock(BufferedImage image, int startX, int startY) {
        double[][] coefficients = dct8x8(readLuminanceBlock(image, startX, startY));
        return coefficients[DCT_C1_U][DCT_C1_V] > coefficients[DCT_C2_U][DCT_C2_V] ? 1 : 0;
    }

    private static double luminanceVariance(BufferedImage image, int startX, int startY) {
        double sum = 0.0;
        double sumSquares = 0.0;
        for (int y = 0; y < DCT_BLOCK_SIZE; y++) {
            for (int x = 0; x < DCT_BLOCK_SIZE; x++) {
                int argb = image.getRGB(startX + x, startY + y);
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                double lum = 0.299 * r + 0.587 * g + 0.114 * b;
                sum += lum;
                sumSquares += lum * lum;
            }
        }
        double mean = sum / 64.0;
        return (sumSquares / 64.0) - (mean * mean);
    }

    private static double[][] readLuminanceBlock(BufferedImage image, int startX, int startY) {
        double[][] block = new double[DCT_BLOCK_SIZE][DCT_BLOCK_SIZE];
        for (int y = 0; y < DCT_BLOCK_SIZE; y++) {
            for (int x = 0; x < DCT_BLOCK_SIZE; x++) {
                int argb = image.getRGB(startX + x, startY + y);
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                block[y][x] = 0.299 * r + 0.587 * g + 0.114 * b;
            }
        }
        return block;
    }

    private static void writeLuminanceDeltaBlock(BufferedImage image, int startX, int startY,
                                                 double[][] original, double[][] updated) {
        for (int y = 0; y < DCT_BLOCK_SIZE; y++) {
            for (int x = 0; x < DCT_BLOCK_SIZE; x++) {
                int argb = image.getRGB(startX + x, startY + y);
                int alpha = (argb >>> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                int originalBlueLsb = b & 1;

                int delta = (int) Math.round(updated[y][x] - original[y][x]);
                int newR = clamp(r + delta);
                int newG = clamp(g + delta);
                int newB = (clamp(b + delta) & 0xFE) | originalBlueLsb;
                image.setRGB(startX + x, startY + y, (alpha << 24) | (newR << 16) | (newG << 8) | newB);
            }
        }
    }

    private static double[][] dct8x8(double[][] input) {
        double[][] output = new double[DCT_BLOCK_SIZE][DCT_BLOCK_SIZE];
        for (int u = 0; u < DCT_BLOCK_SIZE; u++) {
            for (int v = 0; v < DCT_BLOCK_SIZE; v++) {
                double sum = 0.0;
                for (int y = 0; y < DCT_BLOCK_SIZE; y++) {
                    for (int x = 0; x < DCT_BLOCK_SIZE; x++) {
                        sum += input[y][x]
                                * Math.cos(((2 * x + 1) * v * Math.PI) / 16.0)
                                * Math.cos(((2 * y + 1) * u * Math.PI) / 16.0);
                    }
                }
                output[u][v] = 0.25 * alpha(u) * alpha(v) * sum;
            }
        }
        return output;
    }

    private static double[][] idct8x8(double[][] input) {
        double[][] output = new double[DCT_BLOCK_SIZE][DCT_BLOCK_SIZE];
        for (int y = 0; y < DCT_BLOCK_SIZE; y++) {
            for (int x = 0; x < DCT_BLOCK_SIZE; x++) {
                double sum = 0.0;
                for (int u = 0; u < DCT_BLOCK_SIZE; u++) {
                    for (int v = 0; v < DCT_BLOCK_SIZE; v++) {
                        sum += alpha(u) * alpha(v) * input[u][v]
                                * Math.cos(((2 * x + 1) * v * Math.PI) / 16.0)
                                * Math.cos(((2 * y + 1) * u * Math.PI) / 16.0);
                    }
                }
                output[y][x] = 0.25 * sum;
            }
        }
        return output;
    }

    private static double alpha(int index) {
        return index == 0 ? 1.0 / Math.sqrt(2.0) : 1.0;
    }

    private static byte[] bitsToBytes(int[] bits) {
        byte[] bytes = new byte[bits.length / 8];
        for (int i = 0; i < bits.length; i++) {
            bytes[i / 8] = (byte) ((bytes[i / 8] << 1) | bits[i]);
        }
        return bytes;
    }

    private static byte[] hexToBytes(String hex) {
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            int index = i * 2;
            bytes[i] = (byte) Integer.parseInt(hex.substring(index, index + 2), 16);
        }
        return bytes;
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static long crc32(String value) {
        CRC32 crc32 = new CRC32();
        crc32.update(value.getBytes(StandardCharsets.US_ASCII));
        return crc32.getValue();
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static BufferedImage resizeToLongEdge(BufferedImage source, int longEdge) {
        int sourceLongEdge = Math.max(source.getWidth(), source.getHeight());
        if (sourceLongEdge == longEdge || sourceLongEdge <= 0) {
            return source;
        }

        double scale = longEdge / (double) sourceLongEdge;
        int targetWidth = Math.max(DCT_BLOCK_SIZE, (int) Math.round(source.getWidth() * scale));
        int targetHeight = Math.max(DCT_BLOCK_SIZE, (int) Math.round(source.getHeight() * scale));
        int type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage resized = new BufferedImage(targetWidth, targetHeight, type);
        Graphics2D graphics = resized.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }
        return resized;
    }
}

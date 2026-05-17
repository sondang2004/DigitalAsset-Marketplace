package com.digitalasset.download_service.drm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

@Slf4j
@Component
public class ImageSteganographyProcessor implements WatermarkProcessor {

    private static final int DCT_BLOCK_SIZE = 8;
    private static final int FORENSIC_ID_BYTES = 16;
    private static final int FORENSIC_ID_HEX_LENGTH = FORENSIC_ID_BYTES * 2;
    private static final int CHECKSUM_BYTES = 4;
    private static final int DCT_PAYLOAD_BYTES = FORENSIC_ID_HEX_LENGTH + CHECKSUM_BYTES;
    private static final int DCT_PAYLOAD_BITS = DCT_PAYLOAD_BYTES * 8;
    private static final double DCT_THRESHOLD = 14.0;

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
        List<int[]> blocks = selectCentralBlocks(image.getWidth(), image.getHeight());
        if (blocks.size() < bits.length) {
            log.warn("Image too small for DCT watermark: availableBlocks={}, requiredBits={}", blocks.size(), bits.length);
            return;
        }

        for (int i = 0; i < blocks.size(); i++) {
            int[] block = blocks.get(i);
            embedBitInBlock(image, block[0], block[1], bits[i % bits.length]);
        }
    }

    static String extractDctForensicId(BufferedImage image) {
        List<int[]> blocks = selectCentralBlocks(image.getWidth(), image.getHeight());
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

        byte[] idBytes = new byte[FORENSIC_ID_HEX_LENGTH];
        System.arraycopy(payload, 0, idBytes, 0, idBytes.length);
        String forensicId = new String(idBytes, StandardCharsets.US_ASCII);
        if (!forensicId.matches("[0-9a-f]{32}")) {
            return null;
        }

        byte[] checksumBytes = new byte[CHECKSUM_BYTES];
        System.arraycopy(payload, FORENSIC_ID_HEX_LENGTH, checksumBytes, 0, CHECKSUM_BYTES);
        long embeddedCrc = Integer.toUnsignedLong(ByteBuffer.wrap(checksumBytes).getInt());
        return crc32(forensicId) == embeddedCrc ? forensicId : null;
    }

    private static int[] buildWatermarkBits(String forensicId) {
        if (forensicId == null || !forensicId.matches("[0-9a-f]{32}")) {
            throw new IllegalArgumentException("Invalid forensicId");
        }

        byte[] idBytes = forensicId.getBytes(StandardCharsets.US_ASCII);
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

    private static List<int[]> selectCentralBlocks(int width, int height) {
        List<int[]> blocks = new ArrayList<>();
        int startX = alignToBlock(width / 5);
        int endX = alignToBlock(width - width / 5 - DCT_BLOCK_SIZE);
        int startY = alignToBlock(height / 5);
        int endY = alignToBlock(height - height / 5 - DCT_BLOCK_SIZE);

        for (int y = startY; y <= endY; y += DCT_BLOCK_SIZE) {
            for (int x = startX; x <= endX; x += DCT_BLOCK_SIZE) {
                if (x >= 0 && y >= 0 && x + DCT_BLOCK_SIZE <= width && y + DCT_BLOCK_SIZE <= height) {
                    blocks.add(new int[]{x, y});
                }
            }
        }
        return blocks;
    }

    private static int alignToBlock(int value) {
        return Math.max(0, (value / DCT_BLOCK_SIZE) * DCT_BLOCK_SIZE);
    }

    private static void embedBitInBlock(BufferedImage image, int startX, int startY, int bit) {
        double[][] luminance = readLuminanceBlock(image, startX, startY);
        double[][] coefficients = dct8x8(luminance);

        double c1 = coefficients[3][4];
        double c2 = coefficients[4][3];
        if (bit == 1 && c1 <= c2 + DCT_THRESHOLD) {
            double midpoint = (c1 + c2) / 2.0;
            coefficients[3][4] = midpoint + DCT_THRESHOLD / 2.0;
            coefficients[4][3] = midpoint - DCT_THRESHOLD / 2.0;
        } else if (bit == 0 && c2 <= c1 + DCT_THRESHOLD) {
            double midpoint = (c1 + c2) / 2.0;
            coefficients[3][4] = midpoint - DCT_THRESHOLD / 2.0;
            coefficients[4][3] = midpoint + DCT_THRESHOLD / 2.0;
        }

        double[][] updated = idct8x8(coefficients);
        writeLuminanceDeltaBlock(image, startX, startY, luminance, updated);
    }

    private static int extractBitFromBlock(BufferedImage image, int startX, int startY) {
        double[][] coefficients = dct8x8(readLuminanceBlock(image, startX, startY));
        return coefficients[3][4] > coefficients[4][3] ? 1 : 0;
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

    private static long crc32(String value) {
        CRC32 crc32 = new CRC32();
        crc32.update(value.getBytes(StandardCharsets.US_ASCII));
        return crc32.getValue();
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}

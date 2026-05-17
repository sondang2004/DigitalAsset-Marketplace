package com.digitalasset.download_service.drm;

import com.digitalasset.download_service.service.impl.KmsServiceImpl;
import com.digitalasset.download_service.utils.AES256EncryptionUtil;
import com.digitalasset.download_service.utils.DeviceFingerprintGenerator;
import com.digitalasset.download_service.utils.SignedUrlGenerator;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class DrmAndUtilsTest {

    private static final String BASE64_KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

    @Test
    void fingerprintService_ShouldEncryptDecryptPayloadAndForensicFallbackShouldExtractIt() {
        FingerprintService fingerprintService = new FingerprintService();
        ReflectionTestUtils.setField(fingerprintService, "encryptionKey", BASE64_KEY);
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        String encrypted = fingerprintService.generatePayload(userId, productId, "2026-05-17T12:00:00", "device", "hash");
        String decrypted = fingerprintService.decryptPayload(encrypted);

        assertThat(decrypted).isEqualTo(userId + "|" + productId + "|2026-05-17T12:00:00|device|hash");

        ForensicExtractionService extractionService = new ForensicExtractionService(fingerprintService);
        byte[] file = ("content\n--- DRM_PAYLOAD [" + encrypted + "] ---").getBytes(StandardCharsets.UTF_8);
        ForensicExtractionService.ExtractionResult result = extractionService.extractIdentity(file, "file.txt");

        assertThat(result.userId()).isEqualTo(userId);
        assertThat(result.productId()).isEqualTo(productId);
        assertThat(extractionService.extractIdentity("no marker".getBytes(StandardCharsets.UTF_8), "file.txt")).isNull();
        assertThatThrownBy(() -> fingerprintService.decryptPayload("bad-base64"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Decryption error");
    }

    @Test
    void watermarkEngine_ShouldChooseSupportedProcessorOrFallbackForLargeFiles() throws Exception {
        WatermarkProcessor processor = mock(WatermarkProcessor.class);
        FallbackWatermarkProcessor fallback = spy(new FallbackWatermarkProcessor());
        when(processor.supports("text/plain")).thenReturn(true);
        when(processor.process(any(), eq("payload"))).thenReturn(new ByteArrayInputStream("processed".getBytes(StandardCharsets.UTF_8)));
        WatermarkEngine engine = new WatermarkEngine(List.of(processor), fallback);

        String processed = new String(engine.applyWatermark(new ByteArrayInputStream("raw".getBytes(StandardCharsets.UTF_8)), "text/plain", "payload", 10).readAllBytes(), StandardCharsets.UTF_8);
        String large = new String(engine.applyWatermark(new ByteArrayInputStream("raw".getBytes(StandardCharsets.UTF_8)), "text/plain", "payload", 60L * 1024 * 1024).readAllBytes(), StandardCharsets.UTF_8);

        assertThat(processed).isEqualTo("processed");
        assertThat(large).contains("raw").contains("DRM_PAYLOAD [payload]");
        verify(fallback).process(any(), eq("payload"));
    }

    @Test
    void imageAndZipProcessors_ShouldEmbedPayload() throws Exception {
        BufferedImage image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", imageBytes);
        ImageSteganographyProcessor imageProcessor = new ImageSteganographyProcessor();

        InputStream watermarkedImage = imageProcessor.process(new ByteArrayInputStream(imageBytes.toByteArray()), "payload");
        assertThat(watermarkedImage.readAllBytes()).isNotEmpty();
        assertThat(imageProcessor.supports("image/png")).isTrue();
        assertThat(imageProcessor.supports("application/pdf")).isFalse();

        ByteArrayOutputStream zipBytes = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(zipBytes)) {
            zos.putNextEntry(new ZipEntry("readme.txt"));
            zos.write("hello".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        ZipFingerprintProcessor zipProcessor = new ZipFingerprintProcessor();
        byte[] outputZip = zipProcessor.process(new ByteArrayInputStream(zipBytes.toByteArray()), "zip-payload").readAllBytes();
        boolean foundManifest = false;
        boolean foundNotice = false;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(outputZip))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (".manifest.sys".equals(entry.getName())) {
                    foundManifest = true;
                }
                if ("drm_notice.txt".equals(entry.getName())) {
                    foundNotice = true;
                    assertThat(new String(zis.readAllBytes(), StandardCharsets.UTF_8)).contains("zip-payload");
                }
            }
        }
        assertThat(foundManifest).isTrue();
        assertThat(foundNotice).isTrue();
    }

    @Test
    void imageProcessor_ShouldKeepLsbAndAddDctForensicIdForLargeImages() throws Exception {
        FingerprintService fingerprintService = new FingerprintService();
        ReflectionTestUtils.setField(fingerprintService, "encryptionKey", BASE64_KEY);
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String encryptedPayload = fingerprintService.generatePayload(userId, productId, "2026-05-17T12:00:00", "device", "hash");

        BufferedImage image = texturedImage(768, 768);
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", imageBytes);

        ImageSteganographyProcessor processor = new ImageSteganographyProcessor();
        byte[] watermarked = processor.process(new ByteArrayInputStream(imageBytes.toByteArray()), encryptedPayload).readAllBytes();

        ForensicExtractionService extractionService = new ForensicExtractionService(fingerprintService);
        ForensicExtractionService.ExtractionResult result = extractionService.extractIdentity(watermarked, "asset.png");
        assertThat(result.userId()).isEqualTo(userId);
        assertThat(result.productId()).isEqualTo(productId);

        BufferedImage watermarkedImage = ImageIO.read(new ByteArrayInputStream(watermarked));
        assertThat(ImageSteganographyProcessor.extractDctForensicId(watermarkedImage)).isNotBlank();
    }

    @Test
    void imageDctWatermark_ShouldSurviveModerateJpegCompressionAndResize() throws Exception {
        String encryptedPayload = "encrypted-payload-for-dct-robustness-check";
        BufferedImage image = texturedImage(768, 768);
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", imageBytes);

        ImageSteganographyProcessor processor = new ImageSteganographyProcessor();
        byte[] watermarkedBytes = processor.process(new ByteArrayInputStream(imageBytes.toByteArray()), encryptedPayload).readAllBytes();
        BufferedImage watermarked = ImageIO.read(new ByteArrayInputStream(watermarkedBytes));
        String forensicId = ImageSteganographyProcessor.extractDctForensicId(watermarked);

        assertThat(forensicId).isNotBlank();
        assertThat(ImageSteganographyProcessor.extractDctForensicId(jpegRoundTrip(watermarked, 0.90f))).isEqualTo(forensicId);
        assertThat(ImageSteganographyProcessor.extractDctForensicId(jpegRoundTrip(watermarked, 0.80f))).isEqualTo(forensicId);
        assertThat(ImageSteganographyProcessor.extractDctForensicId(resize(watermarked, 720, 720))).isEqualTo(forensicId);
    }

    @Test
    void imageDctWatermark_ShouldFallBackToLsbOnlyForSmallImages() throws Exception {
        BufferedImage image = texturedImage(40, 40);
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", imageBytes);

        ImageSteganographyProcessor processor = new ImageSteganographyProcessor();
        byte[] watermarkedBytes = processor.process(new ByteArrayInputStream(imageBytes.toByteArray()), "payload").readAllBytes();
        BufferedImage watermarked = ImageIO.read(new ByteArrayInputStream(watermarkedBytes));

        assertThat(watermarkedBytes).isNotEmpty();
        assertThat(ImageSteganographyProcessor.extractDctForensicId(watermarked)).isNull();
    }

    @Test
    void pdfProcessorAndForensicPdfExtraction_ShouldEmbedAndExtractPayload() throws Exception {
        FingerprintService fingerprintService = new FingerprintService();
        ReflectionTestUtils.setField(fingerprintService, "encryptionKey", BASE64_KEY);
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String encryptedPayload = fingerprintService.generatePayload(userId, productId, "2026-05-17T12:00:00", "device", "hash");

        ByteArrayOutputStream originalPdf = new ByteArrayOutputStream();
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            document.save(originalPdf);
        }

        PdfWatermarkProcessor processor = new PdfWatermarkProcessor();
        assertThat(processor.supports("application/pdf")).isTrue();
        assertThat(processor.supports("text/plain")).isFalse();

        byte[] watermarkedBytes = processor.process(new ByteArrayInputStream(originalPdf.toByteArray()), encryptedPayload).readAllBytes();
        try (PDDocument watermarked = PDDocument.load(watermarkedBytes)) {
            assertThat(watermarked.getDocumentInformation().getCustomMetadataValue("DRM_TRACKER"))
                    .isEqualTo(encryptedPayload);
        }

        ForensicExtractionService extractionService = new ForensicExtractionService(fingerprintService);
        ForensicExtractionService.ExtractionResult result = extractionService.extractIdentity(watermarkedBytes, "asset.pdf");
        assertThat(result.userId()).isEqualTo(userId);
        assertThat(result.productId()).isEqualTo(productId);

        ByteArrayOutputStream pdfWithBadMetadata = new ByteArrayOutputStream();
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            PDDocumentInformation info = document.getDocumentInformation();
            info.setCustomMetadataValue("DRM_TRACKER", "bad-payload");
            document.save(pdfWithBadMetadata);
        }
        assertThat(extractionService.extractIdentity(pdfWithBadMetadata.toByteArray(), "asset.pdf")).isNull();
    }

    @Test
    void cryptoUtilities_ShouldDecryptKnownPayloadsAndSignUrls() throws Exception {
        AES256EncryptionUtil aes = new AES256EncryptionUtil();
        byte[] iv = "abcdefghijkl".getBytes(StandardCharsets.UTF_8);
        byte[] key = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        byte[] ciphertext = cipher.doFinal("secret-content".getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream encrypted = new ByteArrayOutputStream();
        encrypted.write(iv);
        encrypted.write(ciphertext);

        assertThat(new String(aes.decryptStreamWithKey(new ByteArrayInputStream(encrypted.toByteArray()), BASE64_KEY).readAllBytes(), StandardCharsets.UTF_8))
                .isEqualTo("secret-content");
        assertThatThrownBy(() -> aes.decryptStreamWithKey(new ByteArrayInputStream("short".getBytes(StandardCharsets.UTF_8)), BASE64_KEY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Missing IV");

        KmsServiceImpl kms = new KmsServiceImpl();
        ReflectionTestUtils.setField(kms, "masterKeyString", "1234567890abcdef");
        Cipher aesCipher = Cipher.getInstance("AES");
        aesCipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec("1234567890abcdef".getBytes(StandardCharsets.UTF_8), "AES"));
        String encryptedAssetKey = Base64.getEncoder().encodeToString(aesCipher.doFinal("asset-key".getBytes(StandardCharsets.UTF_8)));
        assertThat(kms.decryptAssetKey(encryptedAssetKey)).isEqualTo("asset-key");

        SignedUrlGenerator signedUrlGenerator = new SignedUrlGenerator();
        ReflectionTestUtils.setField(signedUrlGenerator, "secretKey", "url-secret");
        UUID productId = UUID.randomUUID();
        long future = Instant.now().plusSeconds(60).getEpochSecond();
        String signature = signedUrlGenerator.generateSignature(productId, future);
        assertThat(signedUrlGenerator.verifySignature(productId, future, signature)).isTrue();
        assertThat(signedUrlGenerator.verifySignature(productId, Instant.now().minusSeconds(1).getEpochSecond(), signature)).isFalse();
    }

    @Test
    void deviceFingerprintAndFallbackProcessor_ShouldBeDeterministic() throws Exception {
        DeviceFingerprintGenerator generator = new DeviceFingerprintGenerator();
        String first = generator.generateFingerprint("UA", "Windows", "1920x1080", "1.1.1.1");
        String second = generator.generateFingerprint("UA", "Windows", "1920x1080", "1.1.1.1");
        assertThat(first).isEqualTo(second);

        FallbackWatermarkProcessor fallback = new FallbackWatermarkProcessor();
        assertThat(fallback.supports("anything")).isTrue();
        String result = new String(fallback.process(new ByteArrayInputStream("raw".getBytes(StandardCharsets.UTF_8)), "payload").readAllBytes(), StandardCharsets.UTF_8);
        assertThat(result).contains("raw").contains("DRM_PAYLOAD [payload]");
    }

    private static BufferedImage texturedImage(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int r = (x * 7 + y * 3 + ((x / 11) % 2) * 31) & 0xFF;
                int g = (x * 5 + y * 9 + ((y / 13) % 2) * 29) & 0xFF;
                int b = (x * 2 + y * 11 + ((x + y) / 17) * 19) & 0xFF;
                image.setRGB(x, y, (r << 16) | (g << 8) | b);
            }
        }
        return image;
    }

    private static BufferedImage jpegRoundTrip(BufferedImage image, float quality) throws Exception {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        ImageWriter writer = writers.next();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream imageOutput = new MemoryCacheImageOutputStream(output)) {
            writer.setOutput(imageOutput);
            ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(quality);
            writer.write(null, new javax.imageio.IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
        return ImageIO.read(new ByteArrayInputStream(output.toByteArray()));
    }

    private static BufferedImage resize(BufferedImage image, int width, int height) {
        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = resized.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(image, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return resized;
    }
}

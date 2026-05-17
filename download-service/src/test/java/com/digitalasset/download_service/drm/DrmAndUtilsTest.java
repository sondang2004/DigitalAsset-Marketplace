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
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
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

        BufferedImage image = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int gray = (x * 3 + y * 5) & 0xFF;
                image.setRGB(x, y, (gray << 16) | (gray << 8) | gray);
            }
        }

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
}

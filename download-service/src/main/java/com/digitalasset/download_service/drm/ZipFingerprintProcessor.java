package com.digitalasset.download_service.drm;

import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

@Component
public class ZipFingerprintProcessor implements WatermarkProcessor {

    @Override
    public boolean supports(String mimeType) {
        return "application/zip".equalsIgnoreCase(mimeType) || "application/x-zip-compressed".equalsIgnoreCase(mimeType);
    }

    @Override
    public InputStream process(InputStream input, String fingerprintPayload) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipInputStream zis = new ZipInputStream(input);
             ZipOutputStream zos = new ZipOutputStream(baos)) {

            // Layer 1: Redundancy (Comment)
            zos.setComment("DRM: " + fingerprintPayload);

            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                ZipEntry newEntry = new ZipEntry(entry.getName());
                zos.putNextEntry(newEntry);

                int len;
                while ((len = zis.read(buffer)) > 0) {
                    zos.write(buffer, 0, len);
                }
                
                // Layer 3: Payload redundancy inside recognizable text files
                if (entry.getName().endsWith(".txt") || entry.getName().endsWith(".json") || entry.getName().endsWith(".md")) {
                    String hiddenText = "\n\n/* DRM: " + fingerprintPayload + " */\n";
                    zos.write(hiddenText.getBytes(StandardCharsets.UTF_8));
                }
                zos.closeEntry();
            }

            // Layer 2: Hidden entry
            ZipEntry hiddenEntry = new ZipEntry(".manifest.sys");
            zos.putNextEntry(hiddenEntry);
            zos.write(fingerprintPayload.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        return new ByteArrayInputStream(baos.toByteArray());
    }
}

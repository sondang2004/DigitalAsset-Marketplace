package com.digitalasset.download_service.drm;

import org.springframework.stereotype.Component;
import java.io.*;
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
        // Tạo file tạm để ghi ZIP an toàn
        File tempZip = File.createTempFile("watermarked_", ".zip");
        try (ZipInputStream zis = new ZipInputStream(input);
             FileOutputStream fos = new FileOutputStream(tempZip);
             ZipOutputStream zos = new ZipOutputStream(fos)) {

            // Sao chép toàn bộ entries cũ
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                ZipEntry newEntry = new ZipEntry(entry.getName());
                zos.putNextEntry(newEntry);
                int len;
                while ((len = zis.read(buffer)) > 0) {
                    zos.write(buffer, 0, len);
                }
                zos.closeEntry();
            }

            // Thêm entry ẩn
            ZipEntry hiddenEntry = new ZipEntry(".manifest.sys");
            zos.putNextEntry(hiddenEntry);
            zos.write(fingerprintPayload.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // Thêm một file text để dễ dàng extract (fallback)
            ZipEntry textEntry = new ZipEntry("drm_notice.txt");
            zos.putNextEntry(textEntry);
            String textContent = "DRM_PAYLOAD: " + fingerprintPayload;
            zos.write(textContent.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // Set comment
            zos.setComment("DRM: " + fingerprintPayload);
        }

        // Đọc file tạm thành InputStream để trả về
        FileInputStream fis = new FileInputStream(tempZip);
        // Tự động xóa file sau khi stream đã đọc (không hoàn hảo nhưng tạm ổn)
        return new FileInputStream(tempZip) {
            @Override
            public void close() throws IOException {
                super.close();
                tempZip.delete();
            }
        };
    }
}
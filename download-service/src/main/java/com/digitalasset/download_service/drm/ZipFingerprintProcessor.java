package com.digitalasset.download_service.drm;

import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
        File tempZip = File.createTempFile("watermarked_", ".zip");
        // Khai báo final để sử dụng trong inner class
        final File tempDir = Files.createTempDirectory("zip_extract_").toFile();

        try {
            // 1. Giải nén vào thư mục tạm
            unzip(input, tempDir);

            // 2. Watermark từng file trong thư mục (ảnh, pdf, txt, ...)
            watermarkDirectory(tempDir, fingerprintPayload);

            // 3. Đóng gói lại thành zip mới
            zipDirectory(tempDir, tempZip, fingerprintPayload);

            // 4. Trả về InputStream, xóa file tạm khi đóng
            return new FileInputStream(tempZip) {
                @Override
                public void close() throws IOException {
                    super.close();
                    tempZip.delete();
                    deleteDirectory(tempDir);
                }
            };
        } catch (Exception e) {
            // Dọn dẹp nếu có lỗi
            if (tempZip != null && tempZip.exists()) tempZip.delete();
            if (tempDir != null && tempDir.exists()) deleteDirectory(tempDir);
            throw e;
        }
    }

    private void unzip(InputStream input, File destDir) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(input)) {
            byte[] buffer = new byte[8192];
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                File outFile = new File(destDir, entry.getName());
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    outFile.getParentFile().mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, len);
                        }
                    }
                }
                zis.closeEntry();
            }
        }
    }

    private void watermarkDirectory(File dir, String payload) throws Exception {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.isDirectory()) {
                watermarkDirectory(file, payload);
            } else {
                watermarkFile(file, payload);
            }
        }
    }

    private void watermarkFile(File file, String payload) throws Exception {
        String lowerName = file.getName().toLowerCase();
        // Chỉ watermark các file có thể chứa watermark (ảnh, pdf, video)
        boolean isImage = lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg");
        boolean isPdf = lowerName.endsWith(".pdf");
        boolean isMp4 = lowerName.endsWith(".mp4");
        if (!isImage && !isPdf && !isMp4) return;

        // Đọc file gốc
        byte[] originalBytes = Files.readAllBytes(file.toPath());
        InputStream originalStream = new ByteArrayInputStream(originalBytes);
        InputStream watermarkedStream = null;

        // Chọn processor phù hợp
        if (isImage) {
            ImageSteganographyProcessor imgProc = new ImageSteganographyProcessor();
            String mime = lowerName.endsWith(".png") ? "image/png" : "image/jpeg";
            if (imgProc.supports(mime)) {
                watermarkedStream = imgProc.process(originalStream, payload);
            }
        } else if (isPdf) {
            PdfWatermarkProcessor pdfProc = new PdfWatermarkProcessor();
            if (pdfProc.supports("application/pdf")) {
                watermarkedStream = pdfProc.process(originalStream, payload);
            }
        } else if (isMp4) {
            Mp4WatermarkProcessor mp4Proc = new Mp4WatermarkProcessor();
            if (mp4Proc.supports("video/mp4")) {
                watermarkedStream = mp4Proc.process(originalStream, payload);
            }
        }

        if (watermarkedStream != null) {
            // Ghi đè file đã watermark
            try (FileOutputStream fos = new FileOutputStream(file)) {
                watermarkedStream.transferTo(fos);
            }
        }
    }

    private void zipDirectory(File sourceDir, File zipFile, String payload) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(zipFile);
             ZipOutputStream zos = new ZipOutputStream(fos)) {
            // Thêm toàn bộ file đã watermark
            addDirToZip(sourceDir, sourceDir, zos);

            // Thêm entry ẩn .manifest.sys
            ZipEntry hiddenEntry = new ZipEntry(".manifest.sys");
            zos.putNextEntry(hiddenEntry);
            zos.write(payload.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // Thêm file text drm_notice.txt
            ZipEntry textEntry = new ZipEntry("drm_notice.txt");
            zos.putNextEntry(textEntry);
            String textContent = "DRM_PAYLOAD: " + payload;
            zos.write(textContent.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // Set comment
            zos.setComment("DRM: " + payload);
        }
    }

    private void addDirToZip(File rootDir, File currentDir, ZipOutputStream zos) throws IOException {
        File[] files = currentDir.listFiles();
        if (files == null) return;
        byte[] buffer = new byte[8192];
        for (File file : files) {
            if (file.isDirectory()) {
                addDirToZip(rootDir, file, zos);
            } else {
                String entryName = rootDir.toURI().relativize(file.toURI()).getPath();
                ZipEntry entry = new ZipEntry(entryName);
                zos.putNextEntry(entry);
                try (FileInputStream fis = new FileInputStream(file)) {
                    int len;
                    while ((len = fis.read(buffer)) > 0) {
                        zos.write(buffer, 0, len);
                    }
                }
                zos.closeEntry();
            }
        }
    }

    private void deleteDirectory(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) deleteDirectory(file);
                else file.delete();
            }
        }
        dir.delete();
    }
}
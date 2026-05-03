package com.digitalasset.download_service.drm;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.xmpbox.XMPMetadata;
import org.apache.xmpbox.schema.DublinCoreSchema;
import org.apache.xmpbox.xml.XmpSerializer;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

@Component
public class PdfWatermarkProcessor implements WatermarkProcessor {

    @Override
    public boolean supports(String mimeType) {
        return "application/pdf".equalsIgnoreCase(mimeType);
    }

    @Override
    public InputStream process(InputStream input, String fingerprintPayload) throws Exception {
        try (PDDocument document = PDDocument.load(input)) {
            // 1. XMP metadata (bền hơn custom metadata)
            XMPMetadata xmp = XMPMetadata.createXMPMetadata();
            DublinCoreSchema dc = xmp.createAndAddDublinCoreSchema();
            dc.setDescription(fingerprintPayload);
            XmpSerializer serializer = new XmpSerializer();
            ByteArrayOutputStream xmpBaos = new ByteArrayOutputStream();
            serializer.serialize(xmp, xmpBaos, true);
            PDMetadata metadata = new PDMetadata(document);
            metadata.importXMPMetadata(xmpBaos.toByteArray());
            document.getDocumentCatalog().setMetadata(metadata);

            // 2. Custom metadata (fallback)
            PDDocumentInformation info = document.getDocumentInformation();
            info.setCustomMetadataValue("DRM_TRACKER", fingerprintPayload);

            // 3. Thêm text ẩn (màu xám nhạt, cỡ 8pt) trên mỗi trang – bền hơn
            for (PDPage page : document.getPages()) {
                try (PDPageContentStream cs = new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    cs.beginText();
                    cs.setFont(PDType1Font.HELVETICA, 8);
                    cs.setNonStrokingColor(200, 200, 200); // xám nhạt
                    float width = page.getMediaBox().getWidth();
                    float height = page.getMediaBox().getHeight();
                    // In nhiều lần dàn trải
                    for (float y = 30; y < height - 30; y += 60) {
                        for (float x = 30; x < width - 30; x += 150) {
                            cs.newLineAtOffset(x, y);
                            cs.showText(fingerprintPayload);
                            cs.newLineAtOffset(-x, -y);
                        }
                    }
                    cs.endText();
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return new ByteArrayInputStream(baos.toByteArray());
        }
    }
}
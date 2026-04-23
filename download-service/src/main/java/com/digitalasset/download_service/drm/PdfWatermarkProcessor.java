package com.digitalasset.download_service.drm;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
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
            // Layer 1: Metadata injection
            PDDocumentInformation info = document.getDocumentInformation();
            info.setCustomMetadataValue("DRM_TRACKER", fingerprintPayload);

            // Layer 2 & 3: Content Stream Injection (Survives export)
            if (document.getNumberOfPages() > 0) {
                PDPage firstPage = document.getPage(0);
                
                // Add an invisible micro-text to the top left of the content stream
                try (PDPageContentStream contentStream = new PDPageContentStream(document, firstPage, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    contentStream.beginText();
                    contentStream.setFont(PDType1Font.HELVETICA, 0.1f);
                    contentStream.setNonStrokingColor(255, 255, 255); // White on white usually, or microscopic
                    contentStream.newLineAtOffset(5, 5);
                    contentStream.showText(fingerprintPayload);
                    contentStream.endText();
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return new ByteArrayInputStream(baos.toByteArray());
        }
    }
}

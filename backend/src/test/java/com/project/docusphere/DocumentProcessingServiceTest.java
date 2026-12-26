package com.project.docusphere;

import com.project.docusphere.exception.ApiException;
import com.project.docusphere.service.document.DocumentProcessingService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class DocumentProcessingServiceTest {
    private final DocumentProcessingService service = new DocumentProcessingService();

    @Test void sanitizesPathTraversalFilenames() {
        assertEquals("report.pdf", service.sanitizeFilename("../../etc/passwd/report.pdf"));
        assertEquals("lab.txt", service.sanitizeFilename("C:\\Windows\\Temp\\lab.txt"));
        assertFalse(service.sanitizeFilename("..\\..\\evil.md").contains(".."));
    }

    @Test void extractsValidTextBasedPdfWithPageNumbers() throws Exception {
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument()) {
            PDPage p1 = new PDPage(); doc.addPage(p1);
            try (PDPageContentStream cs = new PDPageContentStream(doc, p1)) {
                cs.beginText(); cs.setFont(PDType1Font.HELVETICA, 12); cs.newLineAtOffset(50, 700);
                cs.showText("Synthetic Lab Report Date 2026-10-01 Fasting Glucose: 142 mg/dL High"); cs.endText();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(); doc.save(out); pdfBytes = out.toByteArray();
        }
        DocumentProcessingService.ExtractionResult res = service.extractFromUpload(new MockMultipartFile("file", "lab.pdf", "application/pdf", pdfBytes));
        assertEquals("pdf", res.fileType());
        assertEquals(1, res.pageCount());
        assertTrue(res.fullText().contains("142 mg/dL"));
    }

    @Test void rejectsScannedBlankPdfWithClearMessage() throws Exception {
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument()) { doc.addPage(new PDPage()); ByteArrayOutputStream out = new ByteArrayOutputStream(); doc.save(out); pdfBytes = out.toByteArray(); }
        ApiException ex = assertThrows(ApiException.class, () -> service.extractFromUpload(new MockMultipartFile("file", "scanned.pdf", "application/pdf", pdfBytes)));
        assertTrue(ex.getMessage().toLowerCase().contains("ocr"));
    }

    @Test void extractsValidDocxSafely() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("word/document.xml"));
            zos.write("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body><w:p><w:r><w:t>Blood Pressure: 138/88 mmHg Elevated</w:t></w:r></w:p><w:p><w:r><w:t>Recommend follow-up visit in 4 weeks.</w:t></w:r></w:p></w:body></w:document>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        DocumentProcessingService.ExtractionResult res = service.extractFromUpload(new MockMultipartFile("file", "visit.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", baos.toByteArray()));
        assertEquals("docx", res.fileType());
        assertTrue(res.fullText().contains("138/88 mmHg"));
    }

    @Test void rejectsUnsupportedExtensionAndFakePdfAndBinaryTxt() {
        assertThrows(ApiException.class, () -> service.extractFromUpload(new MockMultipartFile("file", "malware.exe", "application/octet-stream", "abc".getBytes())));
        assertThrows(ApiException.class, () -> service.extractFromUpload(new MockMultipartFile("file", "fake.pdf", "application/pdf", "not actually pdf".getBytes())));
        assertThrows(ApiException.class, () -> service.extractFromUpload(new MockMultipartFile("file", "bin.txt", "text/plain", new byte[]{0, 1, 2, 3})));
    }

    @Test void summarizesActualContentPreservingFindingsAndHandlesEmptyText() {
        assertTrue(service.summarizeContent("Empty Report", "   ").toLowerCase().contains("no document text"));
        String report = "Lab Report Date: 2026-10-12\nHemoglobin: 13.8 g/dL (normal)\nFasting Glucose: 148 mg/dL High\nLDL Cholesterol: 162 mg/dL Elevated\nRecommend follow-up with primary physician in 2 weeks.\n";
        String summary = service.summarizeContent("Annual Labs", report);
        assertTrue(summary.contains("Automated Extractive Summary"));
        assertTrue(summary.contains("148 mg/dL") && summary.contains("162 mg/dL") && summary.contains("follow-up"));
        assertTrue(service.chunkPages(List.of(new DocumentProcessingService.ExtractedPage(1, report.repeat(10))), 300, 50).size() >= 3);
    }
}

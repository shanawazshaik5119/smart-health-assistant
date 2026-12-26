package com.project.docusphere.service.document;

import com.project.docusphere.exception.ApiException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class DocumentProcessingService {

    public static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "txt", "md", "docx");
    private static final int MAX_DOCX_ENTRIES = 200;
    private static final long MAX_DOCX_XML_BYTES = 10L * 1024L * 1024L;

    private static final Pattern DATE_PATTERN = Pattern.compile(
            "\\b(\\d{4}-\\d{2}-\\d{2}|\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{1,2},?\\s+\\d{4})\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MEASUREMENT_PATTERN = Pattern.compile(
            "(?i)\\b[a-z][a-z0-9/\\s-]{1,30}[:=]?\\s*\\d+(?:\\.\\d+)?(?:/\\d+(?:\\.\\d+)?)?\\s*(mg/dL|mmol/L|g/dL|mmHg|bpm|IU/L|U/L|mcg|mg|kg|lb|%|mEq/L|fL|pg|x10\\^?[39]/uL|K/uL|M/uL)\\b");
    private static final Pattern ABNORMAL_PATTERN = Pattern.compile(
            "(?i)\\b(high|low|elevated|decreased|abnormal|critical|positive|reactive|borderline|out of range|flagged)\\b");
    private static final Pattern RECOMMENDATION_PATTERN = Pattern.compile(
            "(?i)\\b(recommend|advise|follow[- ]?up|repeat|consult|continue|start|discontinue|monitor|avoid|return|refer|lifestyle|hydration|recheck)\\b");
    private static final Pattern MEDICATION_LINE_PATTERN = Pattern.compile(
            "(?i)\\b(\\d+\\s*(mg|mcg|g|ml|units?)|tablet|capsule|once daily|twice daily|three times daily|bid|tid|qd|prn|rx|prescription)\\b");

    @Value("${app.upload.max-bytes:10485760}")
    private long maxUploadBytes = 10485760L;

    public record ExtractedPage(int pageNumber, String text) {}
    public record ExtractionResult(String sanitizedFilename, String fileType, String fullText,
                                   List<ExtractedPage> pages, int pageCount, boolean scannedPdfSuspected) {}
    public record TextChunk(int chunkIndex, Integer pageNumber, String content, int tokenCount) {}

    public ExtractionResult extractFromUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded file cannot be empty");
        if (file.getSize() > maxUploadBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "File exceeds maximum allowed size of " + (maxUploadBytes / (1024 * 1024)) + " MB");
        }
        String sanitizedFilename = sanitizeFilename(file.getOriginalFilename());
        String ext = getExtension(sanitizedFilename);
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Unsupported file format '." + ext + "'. Supported formats: PDF (.pdf), Word (.docx), Plain Text (.txt), Markdown (.md).");
        }
        byte[] bytes;
        try { bytes = file.getBytes(); }
        catch (IOException e) { throw new ApiException(HttpStatus.BAD_REQUEST, "Failed to read uploaded file"); }

        return switch (ext) {
            case "pdf" -> extractPdf(bytes, sanitizedFilename);
            case "docx" -> extractDocx(bytes, sanitizedFilename);
            case "txt", "md" -> extractPlainText(bytes, sanitizedFilename, ext);
            default -> throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported file format");
        };
    }

    public String sanitizeFilename(String rawFilename) {
        if (rawFilename == null || rawFilename.isBlank()) return "document.txt";
        String base = rawFilename.replace('\\', '/');
        int lastSlash = base.lastIndexOf('/');
        if (lastSlash >= 0) base = base.substring(lastSlash + 1);
        base = base.replaceAll("[\\p{Cntrl}<>:\"/\\\\|?*]", "_").trim().replaceAll("\\.\\.+", ".");
        if (base.isBlank() || base.equals(".")) base = "document.txt";
        if (base.length() > 180) {
            int dot = base.lastIndexOf('.');
            String ext = dot > 0 ? base.substring(dot) : "";
            base = base.substring(0, Math.max(1, 180 - ext.length())) + ext;
        }
        return base;
    }

    private String getExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return (dot <= 0 || dot == filename.length() - 1) ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private ExtractionResult extractPdf(byte[] bytes, String filename) {
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D' || bytes[3] != 'F' || bytes[4] != '-') {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "File does not appear to be a valid PDF document");
        }
        try (PDDocument doc = PDDocument.load(bytes)) {
            if (doc.isEncrypted()) throw new ApiException(HttpStatus.BAD_REQUEST, "Encrypted or password-protected PDFs are not supported");
            int pageCount = doc.getNumberOfPages();
            if (pageCount <= 0) throw new ApiException(HttpStatus.BAD_REQUEST, "PDF contains no pages");
            PDFTextStripper stripper = new PDFTextStripper();
            List<ExtractedPage> pages = new ArrayList<>();
            StringBuilder combined = new StringBuilder();
            for (int p = 1; p <= pageCount; p++) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                String pageText = normalizeText(stripper.getText(doc));
                if (!pageText.isBlank()) {
                    pages.add(new ExtractedPage(p, pageText));
                    if (combined.length() > 0) combined.append("\n\n");
                    combined.append(pageText);
                }
            }
            String fullText = combined.toString().trim();
            if (fullText.length() < 10) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "This PDF appears to be scanned or image-based (no extractable text found). OCR is not enabled in this build; upload a text-based PDF or paste the report text.");
            }
            return new ExtractionResult(filename, "pdf", fullText, pages, pageCount, false);
        } catch (InvalidPasswordException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Encrypted or password-protected PDFs are not supported");
        } catch (ApiException e) {
            throw e;
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not parse PDF file; it may be corrupted or malformed");
        }
    }

    private ExtractionResult extractDocx(byte[] bytes, String filename) {
        if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "File does not appear to be a valid DOCX document");
        }
        byte[] docXmlBytes = null;
        int entries = 0;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (++entries > MAX_DOCX_ENTRIES) throw new ApiException(HttpStatus.BAD_REQUEST, "DOCX archive contains too many entries");
                if ("word/document.xml".equals(entry.getName())) {
                    docXmlBytes = readBounded(zis, MAX_DOCX_XML_BYTES);
                    break;
                }
            }
        } catch (ApiException e) {
            throw e;
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read DOCX archive");
        }
        if (docXmlBytes == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid DOCX document: missing word/document.xml");
        String normalized = normalizeText(extractTextFromWordXml(docXmlBytes));
        if (normalized.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded DOCX document contains no readable text");
        return new ExtractionResult(filename, "docx", normalized, List.of(new ExtractedPage(1, normalized)), 1, false);
    }

    private byte[] readBounded(InputStream is, long maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        long total = 0;
        int read;
        while ((read = is.read(buf)) != -1) {
            total += read;
            if (total > maxBytes) throw new ApiException(HttpStatus.BAD_REQUEST, "DOCX content exceeds safe decompression limit");
            out.write(buf, 0, read);
        }
        return out.toByteArray();
    }

    private String extractTextFromWordXml(byte[] xmlBytes) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setExpandEntityReferences(false);
            Document doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(xmlBytes));
            StringBuilder sb = new StringBuilder();
            NodeList paragraphs = doc.getElementsByTagNameNS("*", "p");
            for (int i = 0; i < paragraphs.getLength(); i++) {
                StringBuilder line = new StringBuilder();
                collectWordText(paragraphs.item(i), line);
                String trimmed = line.toString().trim();
                if (!trimmed.isEmpty()) sb.append(trimmed).append('\n');
            }
            return sb.toString();
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not parse DOCX XML content");
        }
    }

    private void collectWordText(Node node, StringBuilder out) {
        String local = node.getLocalName();
        if ("t".equals(local)) { out.append(node.getTextContent()); return; }
        if ("tab".equals(local)) { out.append(' '); return; }
        if ("br".equals(local)) { out.append('\n'); return; }
        NodeList children = node.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) collectWordText(children.item(i), out);
    }

    private ExtractionResult extractPlainText(byte[] bytes, String filename, String ext) {
        for (int i = 0; i < Math.min(bytes.length, 4096); i++) {
            if (bytes[i] == 0) throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Binary content is not allowed for ." + ext + " uploads");
        }
        String normalized = normalizeText(new String(bytes, StandardCharsets.UTF_8));
        if (normalized.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Uploaded text document is empty");
        return new ExtractionResult(filename, ext, normalized, List.of(new ExtractedPage(1, normalized)), 1, false);
    }

    public String normalizeText(String raw) {
        if (raw == null) return "";
        return raw.replace("\r\n", "\n").replace('\r', '\n')
                .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]", "")
                .replaceAll("[\\t ]+", " ").replaceAll(" *\\n *", "\n").replaceAll("\\n{3,}", "\n\n").trim();
    }

    public List<TextChunk> chunkPages(List<ExtractedPage> pages, int targetChars, int overlapChars) {
        int size = Math.max(200, targetChars);
        int overlap = Math.min(size / 2, Math.max(0, overlapChars));
        List<TextChunk> result = new ArrayList<>();
        int idx = 0;
        for (ExtractedPage page : pages) {
            String text = page.text();
            if (text == null || text.isBlank()) continue;
            int start = 0, len = text.length();
            while (start < len) {
                int end = Math.min(start + size, len);
                if (end < len) {
                    int breakPos = findPreferredBreak(text, start + size / 2, end);
                    if (breakPos > start) end = breakPos;
                }
                String chunk = text.substring(start, end).trim();
                if (!chunk.isBlank()) result.add(new TextChunk(idx++, page.pageNumber(), chunk, estimateTokenCount(chunk)));
                if (end >= len) break;
                start = Math.max(start + 1, end - overlap);
            }
        }
        return result;
    }

    private int findPreferredBreak(String text, int minPos, int maxPos) {
        int para = text.lastIndexOf("\n\n", maxPos);
        if (para >= minPos) return para;
        int nl = text.lastIndexOf('\n', maxPos);
        if (nl >= minPos) return nl;
        int sent = Math.max(text.lastIndexOf(". ", maxPos), text.lastIndexOf("; ", maxPos));
        if (sent >= minPos) return sent + 1;
        int space = text.lastIndexOf(' ', maxPos);
        return space >= minPos ? space : maxPos;
    }

    public int estimateTokenCount(String text) {
        return (text == null || text.isBlank()) ? 0 : text.trim().split("\\s+").length;
    }

    public String detectDocumentType(String title, String content) {
        String combined = ((title != null ? title : "") + " " + (content != null ? content : "")).toLowerCase(Locale.ROOT);
        if (combined.matches("(?s).*(hemoglobin|wbc|rbc|platelet|glucose|hba1c|cholesterol|ldl|hdl|triglyceride|creatinine|lab report|reference range|mg/dl|complete blood count|cbc).*")) return "Lab Report";
        if (combined.matches("(?s).*(prescription|rx:|sig:|dispense|refill|take \\d+|once daily|twice daily).*")) return "Prescription";
        if (combined.matches("(?s).*(discharge summary|hospital course|admitted|discharged|condition on discharge).*")) return "Discharge Summary";
        if (combined.matches("(?s).*(x-ray|mri|ct scan|ultrasound|radiology|impression:).*")) return "Imaging Report";
        return "Clinical Note";
    }

    public String summarizeContent(String title, String rawContent) {
        String normalized = normalizeText(rawContent);
        if (normalized.isBlank()) return "No document text was provided to summarize. Add or upload report text to generate an extractive summary.";

        String docType = detectDocumentType(title, normalized);
        String[] lines = normalized.split("\\n+");
        Set<String> dates = new LinkedHashSet<>();
        Matcher dm = DATE_PATTERN.matcher(normalized);
        while (dm.find() && dates.size() < 4) dates.add(dm.group(1));

        List<String> abnormalLines = new ArrayList<>(), measurementLines = new ArrayList<>(),
                recommendationLines = new ArrayList<>(), medicationLines = new ArrayList<>();
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.length() < 4) continue;
            String clipped = clip(line, 200);
            if (ABNORMAL_PATTERN.matcher(line).find() && abnormalLines.size() < 6) abnormalLines.add(clipped);
            if (MEASUREMENT_PATTERN.matcher(line).find() && measurementLines.size() < 6 && !abnormalLines.contains(clipped)) measurementLines.add(clipped);
            if (RECOMMENDATION_PATTERN.matcher(line).find() && recommendationLines.size() < 4) recommendationLines.add(clipped);
            if (MEDICATION_LINE_PATTERN.matcher(line).find() && medicationLines.size() < 5 && !measurementLines.contains(clipped) && !abnormalLines.contains(clipped)) medicationLines.add(clipped);
        }

        StringBuilder out = new StringBuilder();
        out.append("[Automated Extractive Summary — ").append(docType).append(" | verify against original document; not a clinical diagnosis]\n");
        if (!dates.isEmpty()) out.append("Dates mentioned: ").append(String.join(", ", dates)).append('\n');
        if (!abnormalLines.isEmpty()) { out.append("Flagged / Abnormal findings:\n"); abnormalLines.forEach(l -> out.append("• ").append(l).append('\n')); }
        if (!measurementLines.isEmpty()) { out.append("Measurements / Values found:\n"); measurementLines.forEach(l -> out.append("• ").append(l).append('\n')); }
        if (!medicationLines.isEmpty()) { out.append("Medication / Dosing lines:\n"); medicationLines.forEach(l -> out.append("• ").append(l).append('\n')); }
        if (!recommendationLines.isEmpty()) { out.append("Stated recommendations / follow-up:\n"); recommendationLines.forEach(l -> out.append("• ").append(l).append('\n')); }
        if (abnormalLines.isEmpty() && measurementLines.isEmpty() && medicationLines.isEmpty() && recommendationLines.isEmpty()) {
            out.append("Extracted key text (no standard lab measurements or abnormal flags detected):\n• ").append(clip(normalized.replace('\n', ' '), 420));
        }
        return out.toString().trim();
    }

    public String extractSearchSnippet(String text, String query, int maxLen) {
        if (text == null || text.isBlank()) return "";
        if (query == null || query.isBlank()) return clip(text.replace('\n', ' '), maxLen);
        String lowerText = text.toLowerCase(Locale.ROOT), lowerQ = query.trim().toLowerCase(Locale.ROOT);
        int idx = lowerText.indexOf(lowerQ);
        if (idx < 0) {
            for (String term : lowerQ.split("\\s+")) {
                if (term.length() >= 3 && (idx = lowerText.indexOf(term)) >= 0) break;
            }
        }
        if (idx < 0) return clip(text.replace('\n', ' '), maxLen);
        int start = Math.max(0, idx - maxLen / 3), end = Math.min(text.length(), start + maxLen);
        return (start > 0 ? "..." : "") + text.substring(start, end).replace('\n', ' ').trim() + (end < text.length() ? "..." : "");
    }

    private String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3).trim() + "...";
    }
}

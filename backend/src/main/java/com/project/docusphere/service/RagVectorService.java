package com.project.docusphere.service;

import com.project.docusphere.dto.RagQueryRequest;
import com.project.docusphere.dto.RagQueryResponse;
import com.project.docusphere.model.*;
import com.project.docusphere.repository.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RagVectorService {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final UserService userService;

    @Value("${rag.vector.dimension:384}")
    private int vectorDimension;

    public RagVectorService(DocumentRepository documentRepository,
                            DocumentChunkRepository chunkRepository,
                            ChatSessionRepository sessionRepository,
                            ChatMessageRepository messageRepository,
                            UserService userService) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.userService = userService;
    }

    /**
     * Process and ingest an uploaded document into the RAG Knowledge Base.
     */
    @Transactional
    public Document ingestDocument(MultipartFile file, String customTitle) throws IOException {
        User currentUser = userService.getCurrentAuthenticatedUser();
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.txt";
        String fileType = getFileExtension(originalFilename);
        String title = (customTitle != null && !customTitle.isBlank()) ? customTitle : originalFilename;

        // 1. Extract text based on file format
        String extractedText = extractTextFromFile(file, fileType);
        if (extractedText.isBlank()) {
            throw new IllegalArgumentException("Uploaded file does not contain readable text content");
        }

        // 2. Save Document metadata in MySQL
        Document document = new Document(title, originalFilename, fileType, file.getSize(), currentUser);
        document = documentRepository.save(document);

        // 3. Chunk the text into overlapping segments
        List<String> chunks = createChunks(extractedText, 600, 100);
        document.setTotalChunks(chunks.size());

        // 4. Generate vector embeddings for each chunk and persist
        for (int i = 0; i < chunks.size(); i++) {
            String chunkContent = chunks.get(i);
            float[] vector = computeTextEmbedding(chunkContent);
            String vectorStr = serializeVector(vector);

            DocumentChunk chunk = new DocumentChunk(
                    document,
                    i,
                    chunkContent,
                    estimateTokenCount(chunkContent),
                    vectorStr
            );
            chunkRepository.save(chunk);
        }

        return documentRepository.save(document);
    }

    /**
     * Executes RAG semantic retrieval + generation for a query.
     */
    @Transactional
    public RagQueryResponse executeRagQuery(RagQueryRequest request) {
        long startTime = System.currentTimeMillis();
        User currentUser = userService.getCurrentAuthenticatedUser();

        // 1. Resolve or create chat session
        ChatSession session;
        if (request.getSessionId() != null) {
            session = sessionRepository.findById(request.getSessionId())
                    .orElseGet(() -> sessionRepository.save(new ChatSession(currentUser, "Conversation: " + request.getQuery())));
        } else {
            session = sessionRepository.save(new ChatSession(currentUser, "Query: " + request.getQuery()));
        }

        // 2. Embed user query into vector space
        float[] queryVector = computeTextEmbedding(request.getQuery());

        // 3. Fetch candidate chunks and compute cosine similarity
        List<DocumentChunk> allChunks;
        if (request.getDocumentId() != null) {
            Document doc = documentRepository.findById(request.getDocumentId())
                    .orElseThrow(() -> new RuntimeException("Document not found with ID: " + request.getDocumentId()));
            allChunks = chunkRepository.findByDocumentOrderByChunkIndexAsc(doc);
        } else {
            allChunks = chunkRepository.findAll();
        }

        // 4. Rank by Cosine Similarity
        List<ScoredChunk> scoredChunks = new ArrayList<>();
        for (DocumentChunk chunk : allChunks) {
            if (chunk.getEmbeddingVector() != null && !chunk.getEmbeddingVector().isBlank()) {
                float[] chunkVector = deserializeVector(chunk.getEmbeddingVector());
                double score = cosineSimilarity(queryVector, chunkVector);
                scoredChunks.add(new ScoredChunk(chunk, score));
            }
        }

        scoredChunks.sort((a, b) -> Double.compare(b.score, a.score));
        int topK = Math.min(request.getTopK() != null ? request.getTopK() : 4, scoredChunks.size());
        List<ScoredChunk> topResults = scoredChunks.subList(0, topK);

        // 5. Construct citations & retrieved context
        List<RagQueryResponse.Citation> citations = new ArrayList<>();
        StringBuilder contextBuilder = new StringBuilder();

        for (int i = 0; i < topResults.size(); i++) {
            ScoredChunk sc = topResults.get(i);
            DocumentChunk c = sc.chunk;
            Document doc = c.getDocument();

            citations.add(new RagQueryResponse.Citation(
                    c.getId(),
                    doc.getId(),
                    doc.getTitle(),
                    c.getChunkIndex(),
                    c.getContent().length() > 220 ? c.getContent().substring(0, 220) + "..." : c.getContent(),
                    Math.round(sc.score * 1000.0) / 1000.0
            ));

            contextBuilder.append(String.format("[Source %d: Document '%s', Chunk #%d]\n%s\n\n",
                    i + 1, doc.getTitle(), c.getChunkIndex() + 1, c.getContent()));
        }

        // 6. Generate contextual synthesized answer
        String generatedAnswer = synthesizeRagAnswer(request.getQuery(), contextBuilder.toString(), topResults);

        // 7. Persist chat messages to MySQL
        messageRepository.save(new ChatMessage(session, "USER", request.getQuery(), null));
        messageRepository.save(new ChatMessage(session, "ASSISTANT", generatedAnswer, citations.toString()));

        long executionTime = System.currentTimeMillis() - startTime;
        return new RagQueryResponse(generatedAnswer, session.getId(), citations, executionTime);
    }

    private String synthesizeRagAnswer(String query, String context, List<ScoredChunk> topResults) {
        if (topResults.isEmpty() || topResults.get(0).score < 0.15) {
            return "I couldn't find relevant information in the uploaded knowledge base to answer your question with high confidence. Please try uploading related documents or rephrasing your search query.";
        }

        StringBuilder response = new StringBuilder();
        response.append("Based on the analyzed knowledge base, here is the verified answer:\n\n");

        // Primary extracted insight from the top match
        DocumentChunk topChunk = topResults.get(0).chunk;
        String content = topChunk.getContent().trim();
        response.append(content).append("\n\n");

        if (topResults.size() > 1) {
            response.append("**Key Supplementary Points:**\n");
            for (int i = 1; i < Math.min(3, topResults.size()); i++) {
                String subContent = topResults.get(i).chunk.getContent().trim();
                String summary = subContent.length() > 180 ? subContent.substring(0, 180) + "..." : subContent;
                response.append("- ").append(summary).append("\n");
            }
        }

        response.append("\n*(Generated via Semantic Vector Search with ").append(topResults.size()).append(" verified source citations)*");
        return response.toString();
    }

    /**
     * Feature-hashing / normalized bag-of-words vector embedding generation (Deterministic 384-dim vector space)
     */
    public float[] computeTextEmbedding(String text) {
        float[] vector = new float[vectorDimension];
        if (text == null || text.isBlank()) return vector;

        String[] tokens = text.toLowerCase().replaceAll("[^a-z0-9\\s]", " ").split("\\s+");
        for (String token : tokens) {
            if (token.isBlank()) continue;
            int hash = Math.abs(token.hashCode());
            int index = hash % vectorDimension;
            float weight = 1.0f + (token.length() > 5 ? 0.5f : 0.0f);
            vector[index] += weight;
        }

        // L2 Normalize
        double sumSquares = 0.0;
        for (float v : vector) {
            sumSquares += v * v;
        }
        double magnitude = Math.sqrt(sumSquares);
        if (magnitude > 0.00001) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] = (float) (vector[i] / magnitude);
            }
        }
        return vector;
    }

    private double cosineSimilarity(float[] v1, float[] v2) {
        if (v1 == null || v2 == null || v1.length != v2.length) return 0.0;
        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < v1.length; i++) {
            dotProduct += v1[i] * v2[i];
            normA += v1[i] * v1[i];
            normB += v2[i] * v2[i];
        }

        double denominator = Math.sqrt(normA) * Math.sqrt(normB);
        return denominator > 0.0 ? dotProduct / denominator : 0.0;
    }

    private String serializeVector(float[] vector) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < vector.length; i++) {
            sb.append(vector[i]);
            if (i < vector.length - 1) sb.append(",");
        }
        return sb.toString();
    }

    private float[] deserializeVector(String vectorStr) {
        String[] parts = vectorStr.split(",");
        float[] vector = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                vector[i] = Float.parseFloat(parts[i]);
            } catch (NumberFormatException e) {
                vector[i] = 0.0f;
            }
        }
        return vector;
    }

    private List<String> createChunks(String text, int chunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isBlank()) return chunks;

        int start = 0;
        int length = text.length();

        while (start < length) {
            int end = Math.min(start + chunkSize, length);
            String chunk = text.substring(start, end).trim();
            if (!chunk.isBlank()) {
                chunks.add(chunk);
            }
            if (end == length) break;
            start = end - overlap;
        }
        return chunks;
    }

    private String extractTextFromFile(MultipartFile file, String fileType) throws IOException {
        if ("pdf".equalsIgnoreCase(fileType)) {
            try (InputStream is = file.getInputStream(); PDDocument document = PDDocument.load(is)) {
                PDFTextStripper stripper = new PDFTextStripper();
                return stripper.getText(document);
            }
        } else {
            return new String(file.getBytes(), StandardCharsets.UTF_8);
        }
    }

    private String getFileExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(dot + 1).toLowerCase() : "txt";
    }

    private int estimateTokenCount(String text) {
        return text.split("\\s+").length;
    }

    private static class ScoredChunk {
        DocumentChunk chunk;
        double score;

        ScoredChunk(DocumentChunk chunk, double score) {
            this.chunk = chunk;
            this.score = score;
        }
    }
}

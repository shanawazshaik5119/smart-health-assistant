package com.project.docusphere.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.project.docusphere.dto.RagQueryRequest;
import com.project.docusphere.dto.RagQueryResponse;
import com.project.docusphere.exception.ApiException;
import com.project.docusphere.model.*;
import com.project.docusphere.repository.*;
import com.project.docusphere.service.document.DocumentProcessingService;
import com.project.docusphere.service.rag.EmbeddingService;
import com.project.docusphere.service.rag.LlmService;
import com.project.docusphere.service.rag.VectorMath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Service
public class RagVectorService {

    private static final Logger log = LoggerFactory.getLogger(RagVectorService.class);

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final MedicalKnowledgeRepository knowledgeRepository;
    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final UserService userService;
    private final DocumentProcessingService documentProcessingService;
    private final EmbeddingService embeddingService;
    private final LlmService llmService;
    private final ObjectMapper objectMapper;

    @Value("${rag.retrieval.min-score:0.18}")
    private double minSimilarityScore = 0.18;

    @Value("${rag.retrieval.max-context-chars:4500}")
    private int maxContextChars = 4500;

    public RagVectorService(DocumentRepository documentRepository, DocumentChunkRepository chunkRepository,
                            MedicalKnowledgeRepository knowledgeRepository, ChatSessionRepository sessionRepository,
                            ChatMessageRepository messageRepository, UserService userService,
                            DocumentProcessingService documentProcessingService, EmbeddingService embeddingService,
                            LlmService llmService, ObjectMapper objectMapper) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.knowledgeRepository = knowledgeRepository;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.userService = userService;
        this.documentProcessingService = documentProcessingService;
        this.embeddingService = embeddingService;
        this.llmService = llmService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Document ingestDocument(MultipartFile file, String customTitle) {
        User currentUser = userService.getCurrentAuthenticatedUser();
        DocumentProcessingService.ExtractionResult extracted = documentProcessingService.extractFromUpload(file);
        String title = (customTitle != null && !customTitle.isBlank()) ? customTitle.trim() : extracted.sanitizedFilename();
        if (title.length() > 255) title = title.substring(0, 255);
        return persistIndexedDocument(currentUser, title, extracted.sanitizedFilename(), extracted.fileType(), file.getSize(), extracted.pages());
    }

    @Transactional
    public Document indexExtractedText(User owner, String title, String filename, String fileType,
                                       long fileSize, List<DocumentProcessingService.ExtractedPage> pages) {
        return persistIndexedDocument(owner, title, filename, fileType, fileSize, pages);
    }

    private Document persistIndexedDocument(User owner, String title, String filename, String fileType,
                                            long fileSize, List<DocumentProcessingService.ExtractedPage> pages) {
        Document document = documentRepository.save(new Document(title, filename, fileType, fileSize, owner));
        List<DocumentProcessingService.TextChunk> chunks = documentProcessingService.chunkPages(pages, 650, 120);
        if (chunks.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Document did not yield any readable text chunks");
        for (DocumentProcessingService.TextChunk tc : chunks) {
            EmbeddingService.EmbeddingResult emb = embeddingService.embed(tc.content());
            chunkRepository.save(new DocumentChunk(document, tc.chunkIndex(), tc.pageNumber(), tc.content(), tc.tokenCount(), VectorMath.serialize(emb.vector())));
        }
        document.setTotalChunks(chunks.size());
        return documentRepository.save(document);
    }

    @Transactional(readOnly = true)
    public List<Document> listCurrentUserDocuments() {
        return documentRepository.findByUploadedByOrderByCreatedAtDesc(userService.getCurrentAuthenticatedUser());
    }

    @Transactional
    public void deleteCurrentUserDocument(Long id) {
        User currentUser = userService.getCurrentAuthenticatedUser();
        Document doc = documentRepository.findByIdAndUploadedBy(id, currentUser)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Document not found"));
        chunkRepository.deleteByDocument(doc);
        documentRepository.delete(doc);
    }

    @Transactional
    public RagQueryResponse executeRagQuery(RagQueryRequest request) {
        User currentUser = userService.getCurrentAuthenticatedUser();
        int topK = request.getTopK() != null ? Math.min(Math.max(request.getTopK(), 1), 12) : 4;

        ChatSession session;
        if (request.getSessionId() != null) {
            session = sessionRepository.findByIdAndUser(request.getSessionId(), currentUser)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Chat session not found"));
        } else {
            session = sessionRepository.save(new ChatSession(currentUser, "Query: " + clip(request.getQuery().trim(), 80)));
        }

        List<DocumentChunk> candidateChunks;
        if (request.getDocumentId() != null) {
            Document doc = documentRepository.findByIdAndUploadedBy(request.getDocumentId(), currentUser)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Document not found"));
            candidateChunks = chunkRepository.findByDocumentOrderByChunkIndexAsc(doc);
        } else {
            candidateChunks = chunkRepository.findAllByOwnerWithDocument(currentUser);
        }

        List<CandidatePassage> passages = new ArrayList<>();
        for (DocumentChunk chunk : candidateChunks) {
            Document doc = chunk.getDocument();
            passages.add(new CandidatePassage(chunk.getId(), doc.getId(), doc.getTitle(), chunk.getChunkIndex(),
                    chunk.getPageNumber(), "USER_DOCUMENT", chunk.getContent(), chunk.getEmbeddingVector()));
        }

        RagQueryResponse response = runRagOverPassages(request.getQuery(), passages, topK, session.getId());
        messageRepository.save(new ChatMessage(session, "USER", request.getQuery().trim(), null));
        messageRepository.save(new ChatMessage(session, "ASSISTANT", response.getAnswer(), toJson(response.getCitations())));
        return response;
    }

    @Transactional(readOnly = true)
    public RagQueryResponse queryMedicalAssistant(User currentUser, String query, int topK) {
        int k = Math.min(Math.max(topK, 1), 8);
        List<CandidatePassage> passages = new ArrayList<>();
        for (MedicalKnowledge mk : knowledgeRepository.findAll()) {
            passages.add(new CandidatePassage(mk.getId(), null,
                    mk.getTopic() + " — " + (mk.getSourceReference() != null ? mk.getSourceReference() : "Reference"),
                    0, null, "MEDICAL_KNOWLEDGE", mk.getContent(), mk.getEmbeddingVector()));
        }
        for (DocumentChunk chunk : chunkRepository.findAllByOwnerWithDocument(currentUser)) {
            Document doc = chunk.getDocument();
            passages.add(new CandidatePassage(chunk.getId(), doc.getId(), doc.getTitle(), chunk.getChunkIndex(),
                    chunk.getPageNumber(), "USER_DOCUMENT", chunk.getContent(), chunk.getEmbeddingVector()));
        }
        return runRagOverPassages(query, passages, k, null);
    }

    public RagQueryResponse runRagOverPassages(String query, List<CandidatePassage> passages, int topK, Long sessionId) {
        long startTime = System.currentTimeMillis();
        EmbeddingService.EmbeddingResult queryEmb = embeddingService.embed(query);
        float[] queryVector = queryEmb.vector();
        boolean lexicalMode = "lexical_fallback".equals(queryEmb.mode());
        Set<String> queryTokens = lexicalMode ? embeddingService.extractContentTokens(query) : Set.of();

        List<ScoredPassage> scored = new ArrayList<>();
        for (CandidatePassage p : passages) {
            if (p.embeddingVector == null || p.embeddingVector.isBlank()) continue;
            float[] docVec = VectorMath.deserialize(p.embeddingVector);
            double score;
            if (docVec.length == queryVector.length) {
                score = VectorMath.cosineSimilarity(queryVector, docVec);
            } else {
                score = VectorMath.cosineSimilarity(embeddingService.computeLexicalVector(query), embeddingService.computeLexicalVector(p.content));
            }
            if (lexicalMode) {
                Set<String> docTokens = embeddingService.extractContentTokens(p.title + " " + p.content);
                long overlap = queryTokens.stream().filter(docTokens::contains).count();
                if (overlap == 0) continue;
                double coverage = queryTokens.isEmpty() ? 0.0 : (double) overlap / queryTokens.size();
                score = Math.min(1.0, (0.65 * score) + (0.35 * coverage));
                if (overlap == 1 && score < 0.25 && queryTokens.size() >= 3) continue;
            }
            if (score >= minSimilarityScore) scored.add(new ScoredPassage(p, score));
        }

        scored.sort((a, b) -> Double.compare(b.score, a.score));
        List<ScoredPassage> topResults = scored.subList(0, Math.min(topK, scored.size()));

        if (topResults.isEmpty()) {
            LlmService.GenerationResult emptyGen = llmService.generateGroundedAnswer(query, "", 0);
            return new RagQueryResponse(emptyGen.answer(), sessionId, List.of(), System.currentTimeMillis() - startTime,
                    queryEmb.mode(), emptyGen.generationMode(), emptyGen.modelName(), queryEmb.fallbackUsed(), true,
                    combineNotes(queryEmb.note(), emptyGen.statusNote()));
        }

        StringBuilder context = new StringBuilder();
        List<ScoredPassage> contextResults = new ArrayList<>();
        for (int i = 0; i < topResults.size(); i++) {
            ScoredPassage sp = topResults.get(i);
            String pageLabel = sp.passage.pageNumber != null ? ", Page " + sp.passage.pageNumber : "";
            String entry = String.format("[Source %d: %s (%s)%s, Chunk #%d, Score %.3f]\n%s\n\n",
                    i + 1, sp.passage.title, sp.passage.sourceType, pageLabel, sp.passage.chunkIndex + 1, sp.score, sp.passage.content.trim());
            if (context.length() + entry.length() > maxContextChars && !contextResults.isEmpty()) break;
            context.append(entry);
            contextResults.add(sp);
        }

        LlmService.GenerationResult gen = llmService.generateGroundedAnswer(query, context.toString(), contextResults.size());
        Set<Integer> citedNums = gen.referencedSourceNumbers();
        String finalAnswer;
        if (gen.answer() != null && !gen.answer().isBlank()) {
            finalAnswer = gen.answer();
        } else {
            finalAnswer = buildExtractiveFallbackAnswer(contextResults, gen.statusNote());
            citedNums = new LinkedHashSet<>();
            for (int i = 1; i <= contextResults.size(); i++) citedNums.add(i);
        }

        List<RagQueryResponse.Citation> citations = new ArrayList<>();
        for (int i = 0; i < contextResults.size(); i++) {
            ScoredPassage sp = contextResults.get(i);
            CandidatePassage p = sp.passage;
            citations.add(new RagQueryResponse.Citation(p.chunkId, p.documentId, p.title, p.chunkIndex,
                    p.pageNumber, p.sourceType, clip(p.content.trim(), 280),
                    Math.round(sp.score * 1000.0) / 1000.0, citedNums.contains(i + 1)));
        }
        return new RagQueryResponse(finalAnswer, sessionId, citations, System.currentTimeMillis() - startTime,
                queryEmb.mode(), gen.generationMode(), gen.modelName(), queryEmb.fallbackUsed() || gen.fallbackUsed(), false,
                combineNotes(queryEmb.note(), gen.statusNote()));
    }

    private String buildExtractiveFallbackAnswer(List<ScoredPassage> topResults, String statusNote) {
        StringBuilder sb = new StringBuilder();
        sb.append("Retrieved matching evidence excerpts (no external LLM synthesis configured):\n\n");
        for (int i = 0; i < topResults.size(); i++) {
            ScoredPassage sp = topResults.get(i);
            String pagePart = sp.passage.pageNumber != null ? ", Page " + sp.passage.pageNumber : "";
            sb.append(String.format("[Source %d] %s%s (Match %.1f%%):\n%s\n\n",
                    i + 1, sp.passage.title, pagePart, sp.score * 100.0, clip(sp.passage.content.trim(), 480)));
        }
        sb.append("Note: Informational excerpts only — not a medical diagnosis or substitute for professional medical advice.");
        if (statusNote != null && !statusNote.isBlank()) sb.append("\n(").append(statusNote).append(')');
        return sb.toString();
    }

    public float[] computeTextEmbedding(String text) { return embeddingService.embed(text).vector(); }

    private String toJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); }
        catch (JsonProcessingException e) { log.warn("Failed to serialize RAG citations to JSON"); return "[]"; }
    }

    private String combineNotes(String a, String b) {
        if (a == null || a.isBlank()) return b;
        if (b == null || b.isBlank()) return a;
        return a + " " + b;
    }

    private String clip(String s, int max) {
        return s == null ? "" : (s.length() <= max ? s : s.substring(0, max - 3).trim() + "...");
    }

    public record CandidatePassage(Long chunkId, Long documentId, String title, int chunkIndex,
                                   Integer pageNumber, String sourceType, String content, String embeddingVector) {}
    private record ScoredPassage(CandidatePassage passage, double score) {}
}

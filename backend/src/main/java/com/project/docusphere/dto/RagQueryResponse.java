package com.project.docusphere.dto;

import java.util.List;

public class RagQueryResponse {
    private String answer;
    private Long sessionId;
    private List<Citation> citations;
    private long executionTimeMs;
    private String embeddingMode;
    private String generationMode;
    private String modelName;
    private boolean fallbackUsed;
    private boolean insufficientEvidence;
    private String statusNote;

    public static class Citation {
        private Long chunkId;
        private Long documentId;
        private String documentTitle;
        private Integer chunkIndex;
        private Integer pageNumber;
        private String sourceType;
        private String snippet;
        private Double similarityScore;
        private Boolean citedInAnswer;

        public Citation() {}
        public Citation(Long chunkId, Long documentId, String documentTitle, Integer chunkIndex,
                        Integer pageNumber, String sourceType, String snippet, Double similarityScore,
                        Boolean citedInAnswer) {
            this.chunkId = chunkId; this.documentId = documentId; this.documentTitle = documentTitle;
            this.chunkIndex = chunkIndex; this.pageNumber = pageNumber; this.sourceType = sourceType;
            this.snippet = snippet; this.similarityScore = similarityScore; this.citedInAnswer = citedInAnswer;
        }
        public Long getChunkId() { return chunkId; }
        public void setChunkId(Long chunkId) { this.chunkId = chunkId; }
        public Long getDocumentId() { return documentId; }
        public void setDocumentId(Long documentId) { this.documentId = documentId; }
        public String getDocumentTitle() { return documentTitle; }
        public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
        public Integer getChunkIndex() { return chunkIndex; }
        public void setChunkIndex(Integer chunkIndex) { this.chunkIndex = chunkIndex; }
        public Integer getPageNumber() { return pageNumber; }
        public void setPageNumber(Integer pageNumber) { this.pageNumber = pageNumber; }
        public String getSourceType() { return sourceType; }
        public void setSourceType(String sourceType) { this.sourceType = sourceType; }
        public String getSnippet() { return snippet; }
        public void setSnippet(String snippet) { this.snippet = snippet; }
        public Double getSimilarityScore() { return similarityScore; }
        public void setSimilarityScore(Double similarityScore) { this.similarityScore = similarityScore; }
        public Boolean getCitedInAnswer() { return citedInAnswer; }
        public void setCitedInAnswer(Boolean citedInAnswer) { this.citedInAnswer = citedInAnswer; }
    }

    public RagQueryResponse() {}
    public RagQueryResponse(String answer, Long sessionId, List<Citation> citations, long executionTimeMs,
                            String embeddingMode, String generationMode, String modelName,
                            boolean fallbackUsed, boolean insufficientEvidence, String statusNote) {
        this.answer = answer; this.sessionId = sessionId; this.citations = citations;
        this.executionTimeMs = executionTimeMs; this.embeddingMode = embeddingMode;
        this.generationMode = generationMode; this.modelName = modelName;
        this.fallbackUsed = fallbackUsed; this.insufficientEvidence = insufficientEvidence;
        this.statusNote = statusNote;
    }
    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
    public List<Citation> getCitations() { return citations; }
    public void setCitations(List<Citation> citations) { this.citations = citations; }
    public long getExecutionTimeMs() { return executionTimeMs; }
    public void setExecutionTimeMs(long executionTimeMs) { this.executionTimeMs = executionTimeMs; }
    public String getEmbeddingMode() { return embeddingMode; }
    public void setEmbeddingMode(String embeddingMode) { this.embeddingMode = embeddingMode; }
    public String getGenerationMode() { return generationMode; }
    public void setGenerationMode(String generationMode) { this.generationMode = generationMode; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public boolean isFallbackUsed() { return fallbackUsed; }
    public void setFallbackUsed(boolean fallbackUsed) { this.fallbackUsed = fallbackUsed; }
    public boolean isInsufficientEvidence() { return insufficientEvidence; }
    public void setInsufficientEvidence(boolean insufficientEvidence) { this.insufficientEvidence = insufficientEvidence; }
    public String getStatusNote() { return statusNote; }
    public void setStatusNote(String statusNote) { this.statusNote = statusNote; }
}

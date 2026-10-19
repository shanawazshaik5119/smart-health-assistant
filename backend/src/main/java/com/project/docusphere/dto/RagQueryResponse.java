package com.project.docusphere.dto;

import java.util.List;

public class RagQueryResponse {

    private String answer;
    private Long sessionId;
    private List<Citation> citations;
    private long executionTimeMs;

    public static class Citation {
        private Long chunkId;
        private Long documentId;
        private String documentTitle;
        private Integer chunkIndex;
        private String snippet;
        private Double similarityScore;

        public Citation() {}

        public Citation(Long chunkId, Long documentId, String documentTitle, Integer chunkIndex, String snippet, Double similarityScore) {
            this.chunkId = chunkId;
            this.documentId = documentId;
            this.documentTitle = documentTitle;
            this.chunkIndex = chunkIndex;
            this.snippet = snippet;
            this.similarityScore = similarityScore;
        }

        public Long getChunkId() { return chunkId; }
        public void setChunkId(Long chunkId) { this.chunkId = chunkId; }

        public Long getDocumentId() { return documentId; }
        public void setDocumentId(Long documentId) { this.documentId = documentId; }

        public String getDocumentTitle() { return documentTitle; }
        public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }

        public Integer getChunkIndex() { return chunkIndex; }
        public void setChunkIndex(Integer chunkIndex) { this.chunkIndex = chunkIndex; }

        public String getSnippet() { return snippet; }
        public void setSnippet(String snippet) { this.snippet = snippet; }

        public Double getSimilarityScore() { return similarityScore; }
        public void setSimilarityScore(Double similarityScore) { this.similarityScore = similarityScore; }
    }

    public RagQueryResponse() {}

    public RagQueryResponse(String answer, Long sessionId, List<Citation> citations, long executionTimeMs) {
        this.answer = answer;
        this.sessionId = sessionId;
        this.citations = citations;
        this.executionTimeMs = executionTimeMs;
    }

    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public List<Citation> getCitations() { return citations; }
    public void setCitations(List<Citation> citations) { this.citations = citations; }

    public long getExecutionTimeMs() { return executionTimeMs; }
    public void setExecutionTimeMs(long executionTimeMs) { this.executionTimeMs = executionTimeMs; }
}

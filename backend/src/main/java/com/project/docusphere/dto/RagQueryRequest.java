package com.project.docusphere.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RagQueryRequest {
    private Long sessionId;

    @NotBlank(message = "Query text is required")
    @Size(max = 1000, message = "Query must be at most 1000 characters")
    private String query;

    @Min(value = 1, message = "topK must be at least 1")
    @Max(value = 12, message = "topK must be at most 12")
    private Integer topK = 4;

    private Long documentId;

    public RagQueryRequest() {}
    public RagQueryRequest(Long sessionId, String query, Integer topK, Long documentId) {
        this.sessionId = sessionId; this.query = query; this.topK = topK != null ? topK : 4; this.documentId = documentId;
    }
    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }
    public String getQuery() { return query; }
    public void setQuery(String query) { this.query = query; }
    public Integer getTopK() { return topK; }
    public void setTopK(Integer topK) { this.topK = topK; }
    public Long getDocumentId() { return documentId; }
    public void setDocumentId(Long documentId) { this.documentId = documentId; }
}

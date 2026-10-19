package com.project.docusphere.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public class RagQueryRequest {

    private Long sessionId;

    @NotBlank(message = "Query text is required")
    private String query;

    private Integer topK = 4;

    private Long documentId; // Optional filter by specific document

    public RagQueryRequest() {}

    public RagQueryRequest(Long sessionId, String query, Integer topK, Long documentId) {
        this.sessionId = sessionId;
        this.query = query;
        this.topK = topK != null ? topK : 4;
        this.documentId = documentId;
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

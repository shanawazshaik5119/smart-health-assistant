package com.project.docusphere.controller;

import com.project.docusphere.service.rag.EmbeddingService;
import com.project.docusphere.service.rag.LlmService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {
    private final EmbeddingService embeddingService;
    private final LlmService llmService;

    public HealthController(EmbeddingService embeddingService, LlmService llmService) {
        this.embeddingService = embeddingService;
        this.llmService = llmService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "app", "Smart Health Companion (SHC) Backend",
                "version", "2.0.0",
                "embeddingProvider", embeddingService.getConfiguredProvider(),
                "llmProvider", llmService.getConfiguredProvider()
        ));
    }
}

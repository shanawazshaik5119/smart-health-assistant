package com.project.docusphere.controller;

import com.project.docusphere.dto.RagQueryRequest;
import com.project.docusphere.dto.RagQueryResponse;
import com.project.docusphere.exception.ApiException;
import com.project.docusphere.model.ChatMessage;
import com.project.docusphere.model.ChatSession;
import com.project.docusphere.model.User;
import com.project.docusphere.repository.ChatMessageRepository;
import com.project.docusphere.repository.ChatSessionRepository;
import com.project.docusphere.service.RagVectorService;
import com.project.docusphere.service.UserService;
import com.project.docusphere.service.rag.EmbeddingService;
import com.project.docusphere.service.rag.LlmService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rag")
public class RagChatController {
    private final RagVectorService ragVectorService;
    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final UserService userService;
    private final EmbeddingService embeddingService;
    private final LlmService llmService;

    public RagChatController(RagVectorService ragVectorService, ChatSessionRepository sessionRepository,
                             ChatMessageRepository messageRepository, UserService userService,
                             EmbeddingService embeddingService, LlmService llmService) {
        this.ragVectorService = ragVectorService; this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository; this.userService = userService;
        this.embeddingService = embeddingService; this.llmService = llmService;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getRagStatus() {
        return ResponseEntity.ok(Map.of(
                "embeddingProvider", embeddingService.getConfiguredProvider(),
                "vectorDimension", embeddingService.getVectorDimension(),
                "llmProvider", llmService.getConfiguredProvider(),
                "semanticEmbeddingsActive", !"lexical".equals(embeddingService.getConfiguredProvider()),
                "llmGenerationActive", !"none".equals(llmService.getConfiguredProvider()),
                "note", "When embedding provider is 'lexical' or LLM provider is 'none', the system uses an honest offline fallback and never fabricates LLM responses."
        ));
    }

    @PostMapping("/query")
    public ResponseEntity<RagQueryResponse> queryRag(@Valid @RequestBody RagQueryRequest request) {
        return ResponseEntity.ok(ragVectorService.executeRagQuery(request));
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<ChatSession>> getUserSessions() {
        return ResponseEntity.ok(sessionRepository.findByUserOrderByCreatedAtDesc(userService.getCurrentAuthenticatedUser()));
    }

    @GetMapping("/sessions/{sessionId}/messages")
    public ResponseEntity<List<ChatMessage>> getSessionMessages(@PathVariable Long sessionId) {
        User currentUser = userService.getCurrentAuthenticatedUser();
        ChatSession session = sessionRepository.findByIdAndUser(sessionId, currentUser)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Chat session not found"));
        return ResponseEntity.ok(messageRepository.findBySessionOrderByCreatedAtAsc(session));
    }

    @DeleteMapping("/sessions/{sessionId}")
    @Transactional
    public ResponseEntity<Map<String, String>> deleteSession(@PathVariable Long sessionId) {
        User currentUser = userService.getCurrentAuthenticatedUser();
        ChatSession session = sessionRepository.findByIdAndUser(sessionId, currentUser)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Chat session not found"));
        messageRepository.deleteBySession(session);
        sessionRepository.delete(session);
        return ResponseEntity.ok(Map.of("message", "Chat session deleted"));
    }
}

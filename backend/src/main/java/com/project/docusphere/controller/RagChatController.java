package com.project.docusphere.controller;

import com.project.docusphere.dto.RagQueryRequest;
import com.project.docusphere.dto.RagQueryResponse;
import com.project.docusphere.model.ChatMessage;
import com.project.docusphere.model.ChatSession;
import com.project.docusphere.model.User;
import com.project.docusphere.repository.ChatMessageRepository;
import com.project.docusphere.repository.ChatSessionRepository;
import com.project.docusphere.service.RagVectorService;
import com.project.docusphere.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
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

    public RagChatController(RagVectorService ragVectorService,
                             ChatSessionRepository sessionRepository,
                             ChatMessageRepository messageRepository,
                             UserService userService) {
        this.ragVectorService = ragVectorService;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.userService = userService;
    }

    @PostMapping("/query")
    public ResponseEntity<?> queryRag(@Valid @RequestBody RagQueryRequest request) {
        try {
            RagQueryResponse response = ragVectorService.executeRagQuery(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "RAG Query execution failed: " + e.getMessage()));
        }
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<ChatSession>> getUserSessions() {
        User currentUser = userService.getCurrentAuthenticatedUser();
        List<ChatSession> sessions = sessionRepository.findByUserOrderByCreatedAtDesc(currentUser);
        return ResponseEntity.ok(sessions);
    }

    @GetMapping("/sessions/{sessionId}/messages")
    public ResponseEntity<?> getSessionMessages(@PathVariable Long sessionId) {
        return sessionRepository.findById(sessionId)
                .map(session -> {
                    List<ChatMessage> messages = messageRepository.findBySessionOrderByCreatedAtAsc(session);
                    return ResponseEntity.ok(messages);
                })
                .orElse(ResponseEntity.notFound().build());
    }
}

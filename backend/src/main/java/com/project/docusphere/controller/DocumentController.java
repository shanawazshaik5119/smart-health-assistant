package com.project.docusphere.controller;

import com.project.docusphere.model.Document;
import com.project.docusphere.repository.DocumentRepository;
import com.project.docusphere.service.RagVectorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final RagVectorService ragVectorService;
    private final DocumentRepository documentRepository;

    public DocumentController(RagVectorService ragVectorService, DocumentRepository documentRepository) {
        this.ragVectorService = ragVectorService;
        this.documentRepository = documentRepository;
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "File cannot be empty"));
            }

            Document document = ragVectorService.ingestDocument(file, title);

            Map<String, Object> response = new HashMap<>();
            response.put("message", "Document successfully ingested and indexed into Vector Store");
            response.put("documentId", document.getId());
            response.put("title", document.getTitle());
            response.put("totalChunks", document.getTotalChunks());
            response.put("fileType", document.getFileType());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Failed to ingest document: " + e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<List<Document>> listAllDocuments() {
        List<Document> documents = documentRepository.findAllByOrderByCreatedAtDesc();
        return ResponseEntity.ok(documents);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteDocument(@PathVariable Long id) {
        if (!documentRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        documentRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Document and associated vector chunks deleted successfully"));
    }
}

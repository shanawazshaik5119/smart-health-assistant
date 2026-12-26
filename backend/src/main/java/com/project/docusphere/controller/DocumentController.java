package com.project.docusphere.controller;

import com.project.docusphere.model.Document;
import com.project.docusphere.service.RagVectorService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {
    private final RagVectorService ragVectorService;
    public DocumentController(RagVectorService ragVectorService) { this.ragVectorService = ragVectorService; }

    @PostMapping("/upload")
    public ResponseEntity<Map<String, Object>> uploadDocument(@RequestParam("file") MultipartFile file,
                                                              @RequestParam(value = "title", required = false) String title) {
        Document doc = ragVectorService.ingestDocument(file, title);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Document extracted, chunked, and indexed into your private knowledge store");
        response.put("documentId", doc.getId()); response.put("title", doc.getTitle());
        response.put("totalChunks", doc.getTotalChunks()); response.put("fileType", doc.getFileType());
        response.put("fileSize", doc.getFileSize());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<Document>> listMyDocuments() { return ResponseEntity.ok(ragVectorService.listCurrentUserDocuments()); }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteDocument(@PathVariable Long id) {
        ragVectorService.deleteCurrentUserDocument(id);
        return ResponseEntity.ok(Map.of("message", "Document and associated chunks deleted successfully"));
    }
}

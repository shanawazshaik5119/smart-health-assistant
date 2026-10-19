package com.project.docusphere.repository;

import com.project.docusphere.model.Document;
import com.project.docusphere.model.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, Long> {
    List<DocumentChunk> findByDocumentOrderByChunkIndexAsc(Document document);
    List<DocumentChunk> findAll();
    void deleteByDocument(Document document);
}

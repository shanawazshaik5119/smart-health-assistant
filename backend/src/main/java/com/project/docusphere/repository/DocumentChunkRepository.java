package com.project.docusphere.repository;

import com.project.docusphere.model.Document;
import com.project.docusphere.model.DocumentChunk;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, Long> {
    List<DocumentChunk> findByDocumentOrderByChunkIndexAsc(Document document);

    @Query("SELECT c FROM DocumentChunk c JOIN FETCH c.document d WHERE d.uploadedBy = :user ORDER BY d.id ASC, c.chunkIndex ASC")
    List<DocumentChunk> findAllByOwnerWithDocument(@Param("user") User user);

    void deleteByDocument(Document document);
}

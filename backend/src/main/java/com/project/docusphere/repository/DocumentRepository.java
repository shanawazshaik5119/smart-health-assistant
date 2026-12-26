package com.project.docusphere.repository;

import com.project.docusphere.model.Document;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {
    List<Document> findByUploadedByOrderByCreatedAtDesc(User user);
    Optional<Document> findByIdAndUploadedBy(Long id, User user);
}

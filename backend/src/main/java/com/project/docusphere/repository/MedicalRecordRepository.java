package com.project.docusphere.repository;

import com.project.docusphere.model.MedicalRecord;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {
    List<MedicalRecord> findByUserOrderByCreatedAtDesc(User user);
    Optional<MedicalRecord> findByIdAndUser(Long id, User user);

    @Query("""
            SELECT r FROM MedicalRecord r
            WHERE r.user = :user
              AND (
                LOWER(r.title) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(r.summary) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(COALESCE(r.documentType, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(COALESCE(r.rawContent, '')) LIKE LOWER(CONCAT('%', :q, '%'))
              )
            ORDER BY r.createdAt DESC
            """)
    List<MedicalRecord> searchByUserAndContent(@Param("user") User user, @Param("q") String query);
}

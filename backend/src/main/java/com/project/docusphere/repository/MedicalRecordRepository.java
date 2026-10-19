package com.project.docusphere.repository;

import com.project.docusphere.model.MedicalRecord;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {
    List<MedicalRecord> findByUserOrderByCreatedAtDesc(User user);
    List<MedicalRecord> findByUserAndTitleContainingIgnoreCase(User user, String query);
}

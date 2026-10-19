package com.project.docusphere.repository;

import com.project.docusphere.model.MedicalKnowledge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MedicalKnowledgeRepository extends JpaRepository<MedicalKnowledge, Long> {
    List<MedicalKnowledge> findAll();
}

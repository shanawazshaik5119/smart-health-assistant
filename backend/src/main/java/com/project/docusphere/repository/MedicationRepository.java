package com.project.docusphere.repository;

import com.project.docusphere.model.Medication;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MedicationRepository extends JpaRepository<Medication, Long> {
    List<Medication> findByUserOrderByCreatedAtDesc(User user);
    List<Medication> findByUserAndNameIgnoreCase(User user, String name);
}

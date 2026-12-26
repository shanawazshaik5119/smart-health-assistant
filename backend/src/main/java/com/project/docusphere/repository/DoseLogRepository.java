package com.project.docusphere.repository;

import com.project.docusphere.model.DoseLog;
import com.project.docusphere.model.Medication;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DoseLogRepository extends JpaRepository<DoseLog, Long> {
    List<DoseLog> findByUserAndLogDate(User user, String logDate);
    List<DoseLog> findByUserAndLogDateBetween(User user, String startDate, String endDate);
    Optional<DoseLog> findByMedicationAndLogDateAndDoseIndex(Medication medication, String logDate, Integer doseIndex);
    List<DoseLog> findByUserOrderByLogDateDesc(User user);
}

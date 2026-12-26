package com.project.docusphere.repository;

import com.project.docusphere.model.CaregiverAlertLog;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CaregiverAlertLogRepository extends JpaRepository<CaregiverAlertLog, Long> {
    List<CaregiverAlertLog> findTop50ByUserOrderByCreatedAtDesc(User user);
    boolean existsByUserAndEventKeyAndCreatedAtAfter(User user, String eventKey, LocalDateTime since);
}

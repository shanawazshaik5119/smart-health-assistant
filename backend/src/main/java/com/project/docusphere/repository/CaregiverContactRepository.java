package com.project.docusphere.repository;

import com.project.docusphere.model.CaregiverContact;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CaregiverContactRepository extends JpaRepository<CaregiverContact, Long> {
    Optional<CaregiverContact> findByUser(User user);
}

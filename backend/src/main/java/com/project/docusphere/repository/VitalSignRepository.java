package com.project.docusphere.repository;

import com.project.docusphere.model.User;
import com.project.docusphere.model.VitalSign;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VitalSignRepository extends JpaRepository<VitalSign, Long> {
    List<VitalSign> findByUserOrderByCreatedAtDesc(User user);
    Optional<VitalSign> findByIdAndUser(Long id, User user);
}

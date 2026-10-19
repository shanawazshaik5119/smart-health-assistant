package com.project.docusphere.repository;

import com.project.docusphere.model.Appointment;
import com.project.docusphere.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByUserOrderByAppointmentDateAscAppointmentTimeAsc(User user);
}

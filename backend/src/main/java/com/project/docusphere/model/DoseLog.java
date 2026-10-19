package com.project.docusphere.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "dose_logs")
public class DoseLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "medication_id", nullable = false)
    private Medication medication;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "log_date", nullable = false, length = 20)
    private String logDate; // Format: YYYY-MM-DD

    @Column(name = "dose_index", nullable = false)
    private Integer doseIndex = 0;

    @Column(nullable = false)
    private Boolean taken = false;

    @Column(name = "taken_at")
    private LocalDateTime takenAt;

    public DoseLog() {}

    public DoseLog(Medication medication, User user, String logDate, Integer doseIndex, Boolean taken) {
        this.medication = medication;
        this.user = user;
        this.logDate = logDate;
        this.doseIndex = doseIndex;
        this.taken = taken;
        if (Boolean.TRUE.equals(taken)) {
            this.takenAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Medication getMedication() { return medication; }
    public void setMedication(Medication medication) { this.medication = medication; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getLogDate() { return logDate; }
    public void setLogDate(String logDate) { this.logDate = logDate; }

    public Integer getDoseIndex() { return doseIndex; }
    public void setDoseIndex(Integer doseIndex) { this.doseIndex = doseIndex; }

    public Boolean getTaken() { return taken; }
    public void setTaken(Boolean taken) {
        this.taken = taken;
        this.takenAt = Boolean.TRUE.equals(taken) ? LocalDateTime.now() : null;
    }

    public LocalDateTime getTakenAt() { return takenAt; }
    public void setTakenAt(LocalDateTime takenAt) { this.takenAt = takenAt; }
}

package com.project.docusphere.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "vital_signs", indexes = @Index(name = "idx_vitals_user_date", columnList = "user_id,log_date"))
public class VitalSign {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "vital_type", nullable = false, length = 50)
    private String vitalType; // Blood Pressure, Blood Glucose, Weight, Heart Rate

    @Column(name = "vital_value", nullable = false, length = 50)
    private String vitalValue;

    @Column(name = "log_date", nullable = false, length = 20)
    private String logDate;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public VitalSign() {}

    public VitalSign(User user, String vitalType, String vitalValue, String logDate) {
        this.user = user;
        this.vitalType = vitalType;
        this.vitalValue = vitalValue;
        this.logDate = logDate;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getVitalType() { return vitalType; }
    public void setVitalType(String vitalType) { this.vitalType = vitalType; }

    public String getVitalValue() { return vitalValue; }
    public void setVitalValue(String vitalValue) { this.vitalValue = vitalValue; }

    public String getLogDate() { return logDate; }
    public void setLogDate(String logDate) { this.logDate = logDate; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

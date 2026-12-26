package com.project.docusphere.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "medications", indexes = @Index(name = "idx_medications_user", columnList = "user_id"))
public class Medication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    private String dosage;

    @Column(nullable = false, length = 50)
    private String frequency = "Once daily"; // Once daily, Twice daily, Three times daily, As needed

    @Column(name = "time_schedule", nullable = false, length = 20)
    private String timeSchedule = "08:00";

    @Column(name = "food_instructions", length = 100)
    private String foodInstructions = "After meals";

    @Column(name = "expiry_date", length = 20)
    private String expiryDate;

    @Column(name = "stock_quantity")
    private Integer stockQuantity = 30;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Medication() {}

    public Medication(User user, String name, String dosage, String frequency, String timeSchedule, String foodInstructions, String expiryDate, Integer stockQuantity) {
        this.user = user;
        this.name = name;
        this.dosage = dosage;
        this.frequency = frequency != null ? frequency : "Once daily";
        this.timeSchedule = timeSchedule != null ? timeSchedule : "08:00";
        this.foodInstructions = foodInstructions != null ? foodInstructions : "After meals";
        this.expiryDate = expiryDate;
        this.stockQuantity = stockQuantity != null ? stockQuantity : 30;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDosage() { return dosage; }
    public void setDosage(String dosage) { this.dosage = dosage; }

    public String getFrequency() { return frequency; }
    public void setFrequency(String frequency) { this.frequency = frequency; }

    public String getTimeSchedule() { return timeSchedule; }
    public void setTimeSchedule(String timeSchedule) { this.timeSchedule = timeSchedule; }

    public String getFoodInstructions() { return foodInstructions; }
    public void setFoodInstructions(String foodInstructions) { this.foodInstructions = foodInstructions; }

    public String getExpiryDate() { return expiryDate; }
    public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }

    public Integer getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(Integer stockQuantity) { this.stockQuantity = stockQuantity; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

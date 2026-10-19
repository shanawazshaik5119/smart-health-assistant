package com.project.docusphere.controller;

import com.project.docusphere.model.*;
import com.project.docusphere.service.SmartHealthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SmartHealthController {

    private final SmartHealthService healthService;

    public SmartHealthController(SmartHealthService healthService) {
        this.healthService = healthService;
    }

    // --- Profile Endpoints ---
    @GetMapping("/profile")
    public ResponseEntity<PatientProfile> getProfile() {
        return ResponseEntity.ok(healthService.getProfile());
    }

    @PostMapping("/profile")
    public ResponseEntity<PatientProfile> saveProfile(@RequestBody PatientProfile profile) {
        return ResponseEntity.ok(healthService.saveProfile(profile));
    }

    // --- Medication Endpoints ---
    @GetMapping("/medications")
    public ResponseEntity<List<Medication>> getMedications() {
        return ResponseEntity.ok(healthService.getMedications());
    }

    @PostMapping("/medications")
    public ResponseEntity<Medication> addMedication(@RequestBody Medication medication) {
        return ResponseEntity.ok(healthService.addMedication(medication));
    }

    @DeleteMapping("/medications/{id}")
    public ResponseEntity<?> deleteMedication(@PathVariable Long id) {
        healthService.deleteMedication(id);
        return ResponseEntity.ok(Map.of("message", "Medication deleted successfully"));
    }

    @PostMapping("/medications/{id}/toggle-dose")
    public ResponseEntity<?> toggleDose(
            @PathVariable Long id,
            @RequestParam(value = "doseIndex", defaultValue = "0") Integer doseIndex,
            @RequestParam(value = "date", required = false) String date) {
        DoseLog log = healthService.toggleDose(id, doseIndex, date);
        return ResponseEntity.ok(log);
    }

    // --- Reminders & Schedule Endpoints ---
    @GetMapping("/reminders/today")
    public ResponseEntity<Map<String, Object>> getTodaySchedule() {
        return ResponseEntity.ok(healthService.getTodaySchedule());
    }

    // --- Safety Engine Endpoints ---
    @GetMapping("/safety/alerts")
    public ResponseEntity<List<Map<String, String>>> getSafetyAlerts() {
        return ResponseEntity.ok(healthService.computeSafetyAlerts());
    }

    // --- Medical AI RAG Chatbot Endpoint ---
    @PostMapping("/ai/ask")
    public ResponseEntity<Map<String, Object>> askMedicalAssistant(@RequestBody Map<String, String> payload) {
        String query = payload.get("query");
        if (query == null || query.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Query cannot be blank"));
        }
        return ResponseEntity.ok(healthService.askMedicalAssistant(query));
    }

    // --- Appointments Endpoints ---
    @GetMapping("/appointments")
    public ResponseEntity<List<Appointment>> getAppointments() {
        return ResponseEntity.ok(healthService.getAppointments());
    }

    @PostMapping("/appointments")
    public ResponseEntity<Appointment> addAppointment(@RequestBody Appointment appointment) {
        return ResponseEntity.ok(healthService.addAppointment(appointment));
    }

    @DeleteMapping("/appointments/{id}")
    public ResponseEntity<?> deleteAppointment(@PathVariable Long id) {
        healthService.deleteAppointment(id);
        return ResponseEntity.ok(Map.of("message", "Appointment removed successfully"));
    }

    // --- Medical Records Endpoints ---
    @GetMapping("/records")
    public ResponseEntity<List<MedicalRecord>> getRecords() {
        return ResponseEntity.ok(healthService.getRecords());
    }

    @PostMapping("/records")
    public ResponseEntity<MedicalRecord> addRecord(@RequestBody Map<String, String> payload) {
        String title = payload.getOrDefault("title", "Clinical Note");
        String content = payload.getOrDefault("content", "");
        return ResponseEntity.ok(healthService.addRecord(title, content));
    }

    @DeleteMapping("/records/{id}")
    public ResponseEntity<?> deleteRecord(@PathVariable Long id) {
        healthService.deleteRecord(id);
        return ResponseEntity.ok(Map.of("message", "Medical record removed"));
    }

    @GetMapping("/records/search")
    public ResponseEntity<Map<String, Object>> searchRecords(@RequestParam("q") String query) {
        return ResponseEntity.ok(healthService.searchRecords(query));
    }

    // --- Health Vitals Endpoints ---
    @GetMapping("/vitals")
    public ResponseEntity<List<VitalSign>> getVitals() {
        return ResponseEntity.ok(healthService.getVitals());
    }

    @PostMapping("/vitals")
    public ResponseEntity<VitalSign> addVital(@RequestBody Map<String, String> payload) {
        String type = payload.getOrDefault("type", "Blood Pressure");
        String value = payload.getOrDefault("value", "120/80");
        return ResponseEntity.ok(healthService.addVital(type, value));
    }

    // --- Caregiver Endpoints ---
    @GetMapping("/caregiver")
    public ResponseEntity<CaregiverContact> getCaregiver() {
        return ResponseEntity.ok(healthService.getCaregiver());
    }

    @PostMapping("/caregiver")
    public ResponseEntity<CaregiverContact> saveCaregiver(@RequestBody CaregiverContact contact) {
        return ResponseEntity.ok(healthService.saveCaregiver(contact));
    }

    @PostMapping("/caregiver/test-alert")
    public ResponseEntity<Map<String, Object>> sendCaregiverTestAlert(@RequestBody(required = false) Map<String, String> payload) {
        String type = payload != null ? payload.get("type") : "Missed Dose Notification";
        return ResponseEntity.ok(healthService.sendCaregiverAlert(type));
    }
}

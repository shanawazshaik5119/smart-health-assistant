package com.project.docusphere.controller;

import com.project.docusphere.model.*;
import com.project.docusphere.service.SmartHealthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SmartHealthController {
    private final SmartHealthService healthService;
    public SmartHealthController(SmartHealthService healthService) { this.healthService = healthService; }

    @GetMapping("/profile") public ResponseEntity<PatientProfile> getProfile() { return ResponseEntity.ok(healthService.getProfile()); }
    @PostMapping("/profile") public ResponseEntity<PatientProfile> saveProfile(@RequestBody PatientProfile profile) { return ResponseEntity.ok(healthService.saveProfile(profile)); }

    @GetMapping("/medications") public ResponseEntity<List<Medication>> getMedications() { return ResponseEntity.ok(healthService.getMedications()); }
    @PostMapping("/medications") public ResponseEntity<Medication> addMedication(@RequestBody Medication m) { return ResponseEntity.status(HttpStatus.CREATED).body(healthService.addMedication(m)); }
    @PutMapping("/medications/{id}") public ResponseEntity<Medication> updateMedication(@PathVariable Long id, @RequestBody Medication m) { return ResponseEntity.ok(healthService.updateMedication(id, m)); }
    @DeleteMapping("/medications/{id}") public ResponseEntity<Map<String, String>> deleteMedication(@PathVariable Long id) { healthService.deleteMedication(id); return ResponseEntity.ok(Map.of("message", "Medication deleted successfully")); }
    @PostMapping("/medications/{id}/toggle-dose")
    public ResponseEntity<DoseLog> toggleDose(@PathVariable Long id,
                                              @RequestParam(value = "doseIndex", defaultValue = "0") Integer doseIndex,
                                              @RequestParam(value = "date", required = false) String date,
                                              @RequestHeader(value = "X-Timezone", required = false) String tz) {
        return ResponseEntity.ok(healthService.toggleDose(id, doseIndex, date, tz));
    }

    @GetMapping("/reminders/today") public ResponseEntity<Map<String, Object>> getTodaySchedule(@RequestHeader(value = "X-Timezone", required = false) String tz) { return ResponseEntity.ok(healthService.getTodaySchedule(tz)); }
    @GetMapping("/reminders/history") public ResponseEntity<Map<String, Object>> getAdherenceHistory(@RequestParam(value = "days", defaultValue = "7") int days, @RequestHeader(value = "X-Timezone", required = false) String tz) { return ResponseEntity.ok(healthService.getAdherenceHistory(days, tz)); }

    @GetMapping("/safety/alerts") public ResponseEntity<List<Map<String, String>>> getSafetyAlerts() { return ResponseEntity.ok(healthService.computeSafetyAlerts()); }
    @GetMapping("/safety/report") public ResponseEntity<Map<String, Object>> getSafetyReport() { return ResponseEntity.ok(healthService.getSafetyReport()); }

    @PostMapping("/ai/ask")
    public ResponseEntity<Map<String, Object>> askMedicalAssistant(@RequestBody Map<String, String> payload) {
        String query = payload != null ? payload.get("query") : null;
        if (query == null || query.isBlank()) return ResponseEntity.badRequest().body(Map.of("error", "Query cannot be blank"));
        return ResponseEntity.ok(healthService.askMedicalAssistant(query));
    }

    @GetMapping("/appointments") public ResponseEntity<List<Appointment>> getAppointments() { return ResponseEntity.ok(healthService.getAppointments()); }
    @PostMapping("/appointments") public ResponseEntity<Appointment> addAppointment(@RequestBody Appointment a) { return ResponseEntity.status(HttpStatus.CREATED).body(healthService.addAppointment(a)); }
    @DeleteMapping("/appointments/{id}") public ResponseEntity<Map<String, String>> deleteAppointment(@PathVariable Long id) { healthService.deleteAppointment(id); return ResponseEntity.ok(Map.of("message", "Appointment removed successfully")); }

    @GetMapping("/records") public ResponseEntity<List<MedicalRecord>> getRecords() { return ResponseEntity.ok(healthService.getRecords()); }
    @PostMapping("/records")
    public ResponseEntity<MedicalRecord> addRecord(@RequestBody Map<String, String> payload) {
        String title = payload != null ? payload.getOrDefault("title", "Clinical Note") : "Clinical Note";
        String content = payload != null ? payload.getOrDefault("content", "") : "";
        return ResponseEntity.status(HttpStatus.CREATED).body(healthService.addRecord(title, content));
    }
    @PostMapping("/records/upload")
    public ResponseEntity<Map<String, Object>> uploadRecord(@RequestParam("file") MultipartFile file,
                                                            @RequestParam(value = "title", required = false) String title,
                                                            @RequestParam(value = "indexForRag", defaultValue = "true") boolean indexForRag) {
        return ResponseEntity.status(HttpStatus.CREATED).body(healthService.uploadRecordFile(file, title, indexForRag));
    }
    @DeleteMapping("/records/{id}") public ResponseEntity<Map<String, String>> deleteRecord(@PathVariable Long id) { healthService.deleteRecord(id); return ResponseEntity.ok(Map.of("message", "Medical record removed")); }
    @GetMapping("/records/search") public ResponseEntity<Map<String, Object>> searchRecords(@RequestParam(value = "q", defaultValue = "") String query) { return ResponseEntity.ok(healthService.searchRecords(query)); }

    @GetMapping("/vitals") public ResponseEntity<List<VitalSign>> getVitals() { return ResponseEntity.ok(healthService.getVitals()); }
    @PostMapping("/vitals")
    public ResponseEntity<VitalSign> addVital(@RequestBody Map<String, String> payload, @RequestHeader(value = "X-Timezone", required = false) String tz) {
        String type = payload != null ? payload.getOrDefault("type", "Blood Pressure") : "Blood Pressure";
        String value = payload != null ? payload.getOrDefault("value", "") : "";
        return ResponseEntity.status(HttpStatus.CREATED).body(healthService.addVital(type, value, tz));
    }
    @DeleteMapping("/vitals/{id}") public ResponseEntity<Map<String, String>> deleteVital(@PathVariable Long id) { healthService.deleteVital(id); return ResponseEntity.ok(Map.of("message", "Vital sign removed")); }

    @GetMapping("/caregiver") public ResponseEntity<CaregiverContact> getCaregiver() { return ResponseEntity.ok(healthService.getCaregiver()); }
    @PostMapping("/caregiver") public ResponseEntity<CaregiverContact> saveCaregiver(@RequestBody CaregiverContact c) { return ResponseEntity.ok(healthService.saveCaregiver(c)); }
    @PostMapping("/caregiver/test-alert")
    public ResponseEntity<Map<String, Object>> sendCaregiverTestAlert(@RequestBody(required = false) Map<String, String> payload) {
        return ResponseEntity.ok(healthService.sendCaregiverAlert(
                payload != null ? payload.get("type") : "Missed Dose Notification",
                payload != null ? payload.get("eventKey") : null));
    }
    @GetMapping("/caregiver/alerts") public ResponseEntity<List<CaregiverAlertLog>> getCaregiverAlerts() { return ResponseEntity.ok(healthService.getCaregiverAlerts()); }
}

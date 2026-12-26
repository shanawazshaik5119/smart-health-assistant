package com.project.docusphere;

import com.project.docusphere.model.Medication;
import com.project.docusphere.model.PatientProfile;
import com.project.docusphere.service.safety.MedicationSafetyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class MedicationSafetyServiceTest {
    private MedicationSafetyService service;
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    @BeforeEach void setUp() { service = new MedicationSafetyService(); }

    private Medication med(Long id, String name, String dosage, String freq, String time, String expiry) {
        Medication m = new Medication(); m.setId(id); m.setName(name); m.setDosage(dosage);
        m.setFrequency(freq); m.setTimeSchedule(time); m.setExpiryDate(expiry); return m;
    }
    private PatientProfile profile(String allergies, String conditions) {
        PatientProfile p = new PatientProfile(); p.setAllergies(allergies); p.setConditions(conditions); return p;
    }

    @Test void emptyMedicationListProducesNoAlerts() { assertTrue(service.evaluateAlerts(profile("Penicillin", "Hypertension"), List.of(), TODAY).isEmpty()); }
    @Test void detectsPenicillinAllergyWithAmoxicillinCaseInsensitive() {
        List<Map<String, String>> alerts = service.evaluateAlerts(profile("PENICILLIN", null), List.of(med(1L, "amoxicillin", "500mg", "Three times daily", "08:00", null)), TODAY);
        assertTrue(alerts.stream().anyMatch(a -> "ALLERGY-001".equals(a.get("ruleId")) && "Severe".equals(a.get("severity"))));
    }
    @Test void detectsSulfaAllergyCrossReactivity() {
        List<Map<String, String>> alerts = service.evaluateAlerts(profile("sulfa drugs", null), List.of(med(1L, "Sulfamethoxazole", "800mg", "Twice daily", "08:00", null)), TODAY);
        assertTrue(alerts.stream().anyMatch(a -> "ALLERGY-001".equals(a.get("ruleId"))));
    }
    @Test void ignoresMissingAllergiesAndVeryShortNoiseTokens() {
        assertTrue(service.evaluateAlerts(profile("a, ,  ", null), List.of(med(1L, "Atorvastatin", "20mg", "Once daily", "21:00", null)), TODAY).isEmpty());
    }
    @Test void detectsWarfarinAndAspirinInteraction() {
        List<Map<String, String>> alerts = service.evaluateAlerts(profile(null, null),
                List.of(med(1L, "Warfarin", "5mg", "Once daily", "18:00", null), med(2L, "Aspirin", "81mg", "Once daily", "08:00", null)), TODAY);
        assertTrue(alerts.stream().anyMatch(a -> "DDI-001".equals(a.get("ruleId")) && a.get("recommendation") != null));
    }
    @Test void detectsWarfarinAndIbuprofenAndHypertensionPrecaution() {
        List<Map<String, String>> alerts = service.evaluateAlerts(profile(null, "Hypertension, Kidney disease"),
                List.of(med(1L, "Warfarin", "5mg", "Once daily", "18:00", null), med(2L, "Ibuprofen", "400mg", "As needed", "08:00", null)), TODAY);
        assertTrue(alerts.stream().anyMatch(a -> "DDI-002".equals(a.get("ruleId"))));
        assertTrue(alerts.stream().anyMatch(a -> "COND-001".equals(a.get("ruleId"))));
        assertTrue(alerts.stream().anyMatch(a -> "COND-003".equals(a.get("ruleId"))));
    }
    @Test void detectsAspirinWithAsthma() {
        List<Map<String, String>> alerts = service.evaluateAlerts(profile(null, "Asthma"), List.of(med(1L, "Aspirin", "325mg", "As needed", "08:00", null)), TODAY);
        assertTrue(alerts.stream().anyMatch(a -> "COND-005".equals(a.get("ruleId"))));
    }
    @Test void detectsDuplicatesAndConflictingDosages() {
        assertTrue(service.evaluateAlerts(null, List.of(med(1L, "Metformin", "500mg", "Twice daily", "08:00", null), med(2L, "  metformin ", "500mg", "Twice daily", "08:00", null)), TODAY).stream().anyMatch(a -> "DUP-001".equals(a.get("ruleId"))));
        assertTrue(service.evaluateAlerts(null, List.of(med(1L, "Metformin", "500mg", "Once daily", "08:00", null), med(2L, "Metformin", "1000mg", "Twice daily", "08:00", null)), TODAY).stream().anyMatch(a -> "DUP-002".equals(a.get("ruleId"))));
    }
    @Test void detectsExpiredExpiringSoonAndInvalidDates() {
        List<Map<String, String>> alerts = service.evaluateAlerts(null, List.of(
                med(1L, "DrugExpired", "10mg", "Once daily", "08:00", "2026-06-01"),
                med(2L, "DrugSoon", "10mg", "Once daily", "08:00", "2026-07-10"),
                med(3L, "DrugBadDate", "10mg", "Once daily", "08:00", "not-a-date"),
                med(4L, "DrugFine", "10mg", "Once daily", "08:00", "2027-01-01")), TODAY);
        assertTrue(alerts.stream().anyMatch(a -> "EXP-001".equals(a.get("ruleId"))));
        assertTrue(alerts.stream().anyMatch(a -> "EXP-002".equals(a.get("ruleId"))));
        assertTrue(alerts.stream().anyMatch(a -> "EXP-003".equals(a.get("ruleId"))));
        assertFalse(alerts.stream().anyMatch(a -> a.get("title").contains("DrugFine")));
    }
    @Test void detectsMissingDosageAndInvalidTimeSchedule() {
        List<Map<String, String>> alerts = service.evaluateAlerts(null, List.of(med(1L, "Vitamin D", "", "Every moon cycle", "25:99", null)), TODAY);
        assertTrue(alerts.stream().anyMatch(a -> "DQ-002".equals(a.get("ruleId"))));
        assertTrue(alerts.stream().anyMatch(a -> "DQ-003".equals(a.get("ruleId"))));
        assertTrue(alerts.stream().anyMatch(a -> "DQ-004".equals(a.get("ruleId"))));
    }
    @Test void unrelatedSafeMedicationsProduceNoAlertsAndReportIncludesDisclaimer() {
        Map<String, Object> report = service.buildSafetyReport(profile("Latex", "Seasonal rhinitis"),
                List.of(med(1L, "Metformin", "500mg", "Twice daily", "08:00", "2027-12-31"), med(2L, "Atorvastatin", "20mg", "Once daily", "21:00", "2027-12-31")));
        assertEquals(0, report.get("alertCount"));
        assertTrue(String.valueOf(report.get("disclaimer")).contains("not a comprehensive"));
    }
}

package com.project.docusphere.service;

import com.project.docusphere.dto.RagQueryResponse;
import com.project.docusphere.exception.ApiException;
import com.project.docusphere.model.*;
import com.project.docusphere.repository.*;
import com.project.docusphere.service.adherence.AdherenceService;
import com.project.docusphere.service.caregiver.CaregiverAlertService;
import com.project.docusphere.service.document.DocumentProcessingService;
import com.project.docusphere.service.rag.VectorMath;
import com.project.docusphere.service.safety.MedicationSafetyService;
import jakarta.annotation.PostConstruct;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class SmartHealthService {

    private final PatientProfileRepository profileRepository;
    private final MedicationRepository medicationRepository;
    private final DoseLogRepository doseLogRepository;
    private final AppointmentRepository appointmentRepository;
    private final MedicalRecordRepository recordRepository;
    private final VitalSignRepository vitalRepository;
    private final CaregiverContactRepository caregiverRepository;
    private final MedicalKnowledgeRepository knowledgeRepository;
    private final UserService userService;
    private final RagVectorService ragVectorService;
    private final DocumentProcessingService documentProcessingService;
    private final MedicationSafetyService safetyService;
    private final AdherenceService adherenceService;
    private final CaregiverAlertService caregiverAlertService;

    public SmartHealthService(PatientProfileRepository profileRepository, MedicationRepository medicationRepository,
                              DoseLogRepository doseLogRepository, AppointmentRepository appointmentRepository,
                              MedicalRecordRepository recordRepository, VitalSignRepository vitalRepository,
                              CaregiverContactRepository caregiverRepository, MedicalKnowledgeRepository knowledgeRepository,
                              UserService userService, RagVectorService ragVectorService,
                              DocumentProcessingService documentProcessingService, MedicationSafetyService safetyService,
                              AdherenceService adherenceService, CaregiverAlertService caregiverAlertService) {
        this.profileRepository = profileRepository; this.medicationRepository = medicationRepository;
        this.doseLogRepository = doseLogRepository; this.appointmentRepository = appointmentRepository;
        this.recordRepository = recordRepository; this.vitalRepository = vitalRepository;
        this.caregiverRepository = caregiverRepository; this.knowledgeRepository = knowledgeRepository;
        this.userService = userService; this.ragVectorService = ragVectorService;
        this.documentProcessingService = documentProcessingService; this.safetyService = safetyService;
        this.adherenceService = adherenceService; this.caregiverAlertService = caregiverAlertService;
    }

    @PostConstruct
    public void seedMedicalKnowledge() {
        if (knowledgeRepository.count() == 0) {
            List<String[]> entries = List.of(
                    new String[]{"Metformin", "Metformin is an oral biguanide medicine commonly used to help manage blood glucose in type 2 diabetes. Common side effects include mild nausea, stomach upset, and diarrhea. Heavy alcohol intake increases a rare risk of lactic acidosis. Always confirm dosing with your prescriber.", "Educational Reference (ADA / FDA Labeling Summary)"},
                    new String[]{"Amlodipine", "Amlodipine is a dihydropyridine calcium channel blocker used to treat hypertension (high blood pressure) and angina. Common side effects include ankle swelling (peripheral edema), dizziness, and flushing. Do not stop blood pressure medicine abruptly without medical advice.", "Educational Reference (AHA Hypertension Summary)"},
                    new String[]{"Amoxicillin", "Amoxicillin is a beta-lactam penicillin-class antibiotic used for certain bacterial infections. It is contraindicated in patients with known penicillin allergy because of risk of severe allergic reaction (anaphylaxis). Complete prescribed antibiotic courses only as directed by your clinician.", "Educational Reference (IDSA Antibiotic Safety Summary)"},
                    new String[]{"Ibuprofen", "Ibuprofen is a nonsteroidal anti-inflammatory drug (NSAID) used for pain, fever, and inflammation. NSAIDs can cause stomach irritation, sodium/fluid retention, elevated blood pressure, and reduced kidney function, and increase bleeding risk when combined with anticoagulants like warfarin.", "Educational Reference (FDA NSAID Safety Summary)"},
                    new String[]{"Warfarin", "Warfarin is an oral anticoagulant (blood thinner) used to help prevent blood clots. Combining warfarin with aspirin or NSAIDs (such as ibuprofen or naproxen) significantly increases major gastrointestinal and systemic bleeding risk. Regular INR monitoring and pharmacist review are important.", "Educational Reference (CHEST Antithrombotic Summary)"},
                    new String[]{"Atorvastatin", "Atorvastatin is an HMG-CoA reductase inhibitor (statin) used to lower LDL cholesterol and reduce cardiovascular risk. Common side effects are generally mild; unexplained muscle pain, tenderness, or weakness should be reported promptly to a healthcare provider.", "Educational Reference (ACC/AHA Cholesterol Summary)"},
                    new String[]{"Aspirin", "Aspirin (acetylsalicylic acid) is an antiplatelet/NSAID agent used for fever, pain, or physician-directed cardiovascular prevention. It increases bleeding risk when combined with anticoagulants such as warfarin and can trigger respiratory symptoms in aspirin-sensitive asthma.", "Educational Reference (FDA Drug Labeling Summary)"},
                    new String[]{"Lisinopril", "Lisinopril is an ACE inhibitor used to manage high blood pressure and heart failure. Common side effects include a dry cough and lightheadedness. Combining ACE inhibitors with NSAIDs can reduce blood-pressure control and increase kidney stress.", "Educational Reference (AHA/ACC Hypertension Summary)"}
            );
            for (String[] entry : entries) {
                float[] vector = ragVectorService.computeTextEmbedding(entry[0] + " " + entry[1]);
                knowledgeRepository.save(new MedicalKnowledge(entry[0], entry[1], entry[2], VectorMath.serialize(vector)));
            }
        }
    }

    @Transactional
    public PatientProfile getProfile() {
        User user = userService.getCurrentAuthenticatedUser();
        return profileRepository.findByUser(user).orElseGet(() -> profileRepository.save(new PatientProfile(user)));
    }

    @Transactional
    public PatientProfile saveProfile(PatientProfile updated) {
        User user = userService.getCurrentAuthenticatedUser();
        PatientProfile profile = profileRepository.findByUser(user).orElseGet(() -> new PatientProfile(user));
        if (updated.getAge() != null && (updated.getAge() < 0 || updated.getAge() > 150)) throw new ApiException(HttpStatus.BAD_REQUEST, "Age must be between 0 and 150");
        if (updated.getHeight() != null && (updated.getHeight() <= 0 || updated.getHeight() > 300)) throw new ApiException(HttpStatus.BAD_REQUEST, "Height must be between 0 and 300 cm");
        if (updated.getWeight() != null && (updated.getWeight() <= 0 || updated.getWeight() > 500)) throw new ApiException(HttpStatus.BAD_REQUEST, "Weight must be between 0 and 500 kg");
        profile.setAge(updated.getAge()); profile.setGender(trimOrNull(updated.getGender(), 20));
        profile.setDateOfBirth(trimOrNull(updated.getDateOfBirth(), 30)); profile.setBloodType(trimOrNull(updated.getBloodType(), 10));
        profile.setHeight(updated.getHeight()); profile.setWeight(updated.getWeight());
        profile.setPhone(trimOrNull(updated.getPhone(), 50)); profile.setAddress(trimOrNull(updated.getAddress(), 255));
        profile.setEmergencyContact(trimOrNull(updated.getEmergencyContact(), 150));
        profile.setProfileImageUrl(sanitizeHttpUrl(updated.getProfileImageUrl()));
        profile.setAllergies(trimOrNull(updated.getAllergies(), 2000)); profile.setConditions(trimOrNull(updated.getConditions(), 2000));
        return profileRepository.save(profile);
    }

    @Transactional(readOnly = true)
    public List<Medication> getMedications() { return medicationRepository.findByUserOrderByCreatedAtDesc(userService.getCurrentAuthenticatedUser()); }

    @Transactional
    public Medication addMedication(Medication med) {
        User user = userService.getCurrentAuthenticatedUser();
        validateMedicationFields(med);
        return medicationRepository.save(new Medication(user, med.getName().trim(), med.getDosage().trim(),
                defaultIfBlank(med.getFrequency(), "Once daily"), defaultIfBlank(med.getTimeSchedule(), "08:00"),
                defaultIfBlank(med.getFoodInstructions(), "After meals"), trimOrNull(med.getExpiryDate(), 20),
                med.getStockQuantity() != null ? Math.max(0, med.getStockQuantity()) : 30));
    }

    @Transactional
    public Medication updateMedication(Long id, Medication updated) {
        User user = userService.getCurrentAuthenticatedUser();
        Medication existing = medicationRepository.findByIdAndUser(id, user).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Medication not found"));
        validateMedicationFields(updated);
        existing.setName(updated.getName().trim()); existing.setDosage(updated.getDosage().trim());
        existing.setFrequency(defaultIfBlank(updated.getFrequency(), "Once daily"));
        existing.setTimeSchedule(defaultIfBlank(updated.getTimeSchedule(), "08:00"));
        existing.setFoodInstructions(defaultIfBlank(updated.getFoodInstructions(), "After meals"));
        existing.setExpiryDate(trimOrNull(updated.getExpiryDate(), 20));
        if (updated.getStockQuantity() != null) existing.setStockQuantity(Math.max(0, updated.getStockQuantity()));
        return medicationRepository.save(existing);
    }

    @Transactional
    public void deleteMedication(Long id) {
        User user = userService.getCurrentAuthenticatedUser();
        Medication med = medicationRepository.findByIdAndUser(id, user).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Medication not found"));
        medicationRepository.delete(med);
    }

    @Transactional
    public DoseLog toggleDose(Long medId, Integer doseIndex, String date, String timezoneHeader) {
        User user = userService.getCurrentAuthenticatedUser();
        Medication med = medicationRepository.findByIdAndUser(medId, user).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Medication not found"));
        int dIndex = doseIndex != null ? doseIndex : 0;
        int maxAllowed = adherenceService.isAsNeeded(med.getFrequency()) ? 10 : Math.max(1, adherenceService.getScheduledDoseCount(med.getFrequency()));
        if (dIndex < 0 || dIndex >= maxAllowed) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid doseIndex for medication schedule");
        ZoneId zoneId = adherenceService.resolveZoneId(timezoneHeader);
        String logDate;
        if (date != null && !date.isBlank()) {
            try { logDate = LocalDate.parse(date.trim()).toString(); }
            catch (DateTimeParseException e) { throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid date format; expected YYYY-MM-DD"); }
        } else logDate = adherenceService.currentDate(zoneId).toString();
        DoseLog log = doseLogRepository.findByMedicationAndLogDateAndDoseIndex(med, logDate, dIndex)
                .orElseGet(() -> new DoseLog(med, user, logDate, dIndex, false));
        log.setTaken(!Boolean.TRUE.equals(log.getTaken()));
        try { return doseLogRepository.save(log); }
        catch (DataIntegrityViolationException ex) {
            DoseLog existing = doseLogRepository.findByMedicationAndLogDateAndDoseIndex(med, logDate, dIndex)
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "Dose log conflict; please retry"));
            existing.setTaken(!Boolean.TRUE.equals(existing.getTaken()));
            return doseLogRepository.save(existing);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTodaySchedule(String timezoneHeader) {
        User user = userService.getCurrentAuthenticatedUser();
        ZoneId zoneId = adherenceService.resolveZoneId(timezoneHeader);
        String today = adherenceService.currentDate(zoneId).toString();
        return adherenceService.buildTodaySchedule(medicationRepository.findByUserOrderByCreatedAtDesc(user), doseLogRepository.findByUserAndLogDate(user, today), zoneId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAdherenceHistory(int days, String timezoneHeader) {
        User user = userService.getCurrentAuthenticatedUser();
        ZoneId zoneId = adherenceService.resolveZoneId(timezoneHeader);
        int windowDays = Math.min(Math.max(days, 1), 31);
        LocalDate end = adherenceService.currentDate(zoneId), start = end.minusDays(windowDays - 1L);
        return adherenceService.buildAdherenceHistory(medicationRepository.findByUserOrderByCreatedAtDesc(user),
                doseLogRepository.findByUserAndLogDateBetween(user, start.toString(), end.toString()), windowDays, zoneId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, String>> computeSafetyAlerts() {
        User user = userService.getCurrentAuthenticatedUser();
        return safetyService.evaluateAlerts(profileRepository.findByUser(user).orElse(null), medicationRepository.findByUserOrderByCreatedAtDesc(user));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSafetyReport() {
        User user = userService.getCurrentAuthenticatedUser();
        return safetyService.buildSafetyReport(profileRepository.findByUser(user).orElse(null), medicationRepository.findByUserOrderByCreatedAtDesc(user));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> askMedicalAssistant(String query) {
        RagQueryResponse rag = ragVectorService.queryMedicalAssistant(userService.getCurrentAuthenticatedUser(), query.trim(), 4);
        List<Map<String, Object>> citations = new ArrayList<>();
        for (RagQueryResponse.Citation c : rag.getCitations()) {
            Map<String, Object> cit = new LinkedHashMap<>();
            cit.put("topic", c.getDocumentTitle());
            cit.put("source", "USER_DOCUMENT".equals(c.getSourceType())
                    ? "Your Uploaded Document" + (c.getPageNumber() != null ? " (Page " + c.getPageNumber() + ")" : "")
                    : "Built-in Educational Knowledge");
            cit.put("sourceType", c.getSourceType());
            cit.put("similarity", Math.round(c.getSimilarityScore() * 1000.0) / 10.0);
            cit.put("snippet", c.getSnippet());
            cit.put("citedInAnswer", Boolean.TRUE.equals(c.getCitedInAnswer()));
            citations.add(cit);
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("answer", rag.getAnswer()); response.put("citations", citations);
        response.put("latencyMs", rag.getExecutionTimeMs()); response.put("embeddingMode", rag.getEmbeddingMode());
        response.put("generationMode", rag.getGenerationMode()); response.put("modelName", rag.getModelName());
        response.put("fallbackUsed", rag.isFallbackUsed()); response.put("insufficientEvidence", rag.isInsufficientEvidence());
        response.put("statusNote", rag.getStatusNote());
        return response;
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointments() { return appointmentRepository.findByUserOrderByAppointmentDateAscAppointmentTimeAsc(userService.getCurrentAuthenticatedUser()); }

    @Transactional
    public Appointment addAppointment(Appointment appt) {
        User user = userService.getCurrentAuthenticatedUser();
        if (appt.getDoctorName() == null || appt.getDoctorName().isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Doctor name is required");
        if (appt.getAppointmentDate() == null || appt.getAppointmentDate().isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Appointment date is required");
        if (appt.getAppointmentTime() == null || appt.getAppointmentTime().isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Appointment time is required");
        return appointmentRepository.save(new Appointment(user, appt.getDoctorName().trim(), appt.getAppointmentDate().trim(), appt.getAppointmentTime().trim(), trimOrNull(appt.getNotes(), 2000)));
    }

    @Transactional
    public void deleteAppointment(Long id) {
        User user = userService.getCurrentAuthenticatedUser();
        Appointment appt = appointmentRepository.findByIdAndUser(id, user).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Appointment not found"));
        appointmentRepository.delete(appt);
    }

    @Transactional(readOnly = true)
    public List<MedicalRecord> getRecords() { return recordRepository.findByUserOrderByCreatedAtDesc(userService.getCurrentAuthenticatedUser()); }

    @Transactional
    public MedicalRecord addRecord(String title, String rawContent) {
        User user = userService.getCurrentAuthenticatedUser();
        String cleanTitle = (title == null || title.isBlank()) ? "Clinical Note" : title.trim();
        if (cleanTitle.length() > 200) cleanTitle = cleanTitle.substring(0, 200);
        String normalized = documentProcessingService.normalizeText(rawContent);
        return recordRepository.save(new MedicalRecord(user, cleanTitle,
                documentProcessingService.detectDocumentType(cleanTitle, normalized),
                documentProcessingService.summarizeContent(cleanTitle, normalized), normalized));
    }

    @Transactional
    public Map<String, Object> uploadRecordFile(MultipartFile file, String titleOverride, boolean indexForRag) {
        User user = userService.getCurrentAuthenticatedUser();
        DocumentProcessingService.ExtractionResult extracted = documentProcessingService.extractFromUpload(file);
        String title = (titleOverride != null && !titleOverride.isBlank()) ? titleOverride.trim() : extracted.sanitizedFilename();
        if (title.length() > 200) title = title.substring(0, 200);
        MedicalRecord savedRecord = recordRepository.save(new MedicalRecord(user, title,
                documentProcessingService.detectDocumentType(title, extracted.fullText()),
                documentProcessingService.summarizeContent(title, extracted.fullText()), extracted.fullText()));
        Long indexedDocId = indexForRag ? ragVectorService.indexExtractedText(user, title, extracted.sanitizedFilename(), extracted.fileType(), file.getSize(), extracted.pages()).getId() : null;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("record", savedRecord); result.put("fileType", extracted.fileType());
        result.put("pageCount", extracted.pageCount()); result.put("indexedDocumentId", indexedDocId);
        return result;
    }

    @Transactional
    public void deleteRecord(Long id) {
        User user = userService.getCurrentAuthenticatedUser();
        MedicalRecord record = recordRepository.findByIdAndUser(id, user).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Medical record not found"));
        recordRepository.delete(record);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> searchRecords(String query) {
        User user = userService.getCurrentAuthenticatedUser();
        String trimmed = query == null ? "" : query.trim();
        List<MedicalRecord> matches = trimmed.isBlank() ? recordRepository.findByUserOrderByCreatedAtDesc(user) : recordRepository.searchByUserAndContent(user, trimmed);
        Map<Long, String> snippets = new LinkedHashMap<>();
        if (!trimmed.isBlank()) {
            for (MedicalRecord r : matches) {
                snippets.put(r.getId(), documentProcessingService.extractSearchSnippet(
                        (r.getRawContent() != null && !r.getRawContent().isBlank()) ? r.getRawContent() : r.getSummary(), trimmed, 220));
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("intent", classifyIntent(trimmed)); result.put("query", trimmed);
        result.put("count", matches.size()); result.put("records", matches); result.put("snippets", snippets);
        return result;
    }

    public String classifyIntent(String q) {
        if (q == null || q.isBlank()) return "GENERAL_SEARCH";
        String lower = q.toLowerCase(Locale.ROOT);
        if (lower.matches(".*(blood|lab|test|glucose|hba1c|cholesterol|lipid|sugar|cbc|hemoglobin|creatinine).*")) return "SEARCH_LAB_RESULT";
        if (lower.matches(".*(prescri|medication|medicine|dose|tablet|pill|refill|rx).*")) return "SEARCH_PRESCRIPTION";
        if (lower.matches(".*(visit|checkup|appointment|doctor|consult|clinic|discharge).*")) return "SEARCH_VISIT_NOTE";
        return "GENERAL_SEARCH";
    }

    @Transactional(readOnly = true)
    public List<VitalSign> getVitals() { return vitalRepository.findByUserOrderByCreatedAtDesc(userService.getCurrentAuthenticatedUser()); }

    @Transactional
    public VitalSign addVital(String type, String value, String timezoneHeader) {
        User user = userService.getCurrentAuthenticatedUser();
        String cleanValue = value == null ? "" : value.trim();
        if (cleanValue.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Vital reading value is required");
        if (cleanValue.length() > 50) throw new ApiException(HttpStatus.BAD_REQUEST, "Vital reading value is too long");
        ZoneId zoneId = adherenceService.resolveZoneId(timezoneHeader);
        return vitalRepository.save(new VitalSign(user, defaultIfBlank(type, "Blood Pressure"), cleanValue, adherenceService.currentDate(zoneId).toString()));
    }

    @Transactional
    public void deleteVital(Long id) {
        User user = userService.getCurrentAuthenticatedUser();
        VitalSign vital = vitalRepository.findByIdAndUser(id, user).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Vital sign entry not found"));
        vitalRepository.delete(vital);
    }

    @Transactional(readOnly = true)
    public CaregiverContact getCaregiver() {
        User user = userService.getCurrentAuthenticatedUser();
        return caregiverRepository.findByUser(user).orElseGet(() -> new CaregiverContact(user, "", "", "", false));
    }

    @Transactional
    public CaregiverContact saveCaregiver(CaregiverContact contact) {
        User user = userService.getCurrentAuthenticatedUser();
        CaregiverContact existing = caregiverRepository.findByUser(user).orElseGet(() -> new CaregiverContact(user, "", "", "", false));
        if (contact.getName() == null || contact.getName().isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Caregiver name is required");
        existing.setName(trimOrNull(contact.getName(), 100)); existing.setPhone(trimOrNull(contact.getPhone(), 50));
        existing.setEmail(trimOrNull(contact.getEmail(), 100)); existing.setNotifyOnMissedDose(Boolean.TRUE.equals(contact.getNotifyOnMissedDose()));
        return caregiverRepository.save(existing);
    }

    @Transactional
    public Map<String, Object> sendCaregiverAlert(String alertType, String eventKey) {
        User user = userService.getCurrentAuthenticatedUser();
        return caregiverAlertService.triggerAlert(user, caregiverRepository.findByUser(user).orElse(null), alertType, eventKey);
    }

    @Transactional(readOnly = true)
    public List<CaregiverAlertLog> getCaregiverAlerts() { return caregiverAlertService.getAlertHistory(userService.getCurrentAuthenticatedUser()); }

    private void validateMedicationFields(Medication med) {
        if (med == null || med.getName() == null || med.getName().isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Medication name is required");
        if (med.getDosage() == null || med.getDosage().isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Medication dosage is required");
        if (med.getName().trim().length() > 100) throw new ApiException(HttpStatus.BAD_REQUEST, "Medication name must be at most 100 characters");
        if (med.getDosage().trim().length() > 50) throw new ApiException(HttpStatus.BAD_REQUEST, "Dosage must be at most 50 characters");
        if (med.getExpiryDate() != null && !med.getExpiryDate().isBlank()) {
            try { LocalDate.parse(med.getExpiryDate().trim()); }
            catch (DateTimeParseException e) { throw new ApiException(HttpStatus.BAD_REQUEST, "Expiry date must use YYYY-MM-DD format"); }
        }
    }

    private String sanitizeHttpUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            String scheme = URI.create(raw.trim()).getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http"))) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Profile image URL must start with http:// or https://");
            }
            return raw.trim();
        } catch (IllegalArgumentException e) { throw new ApiException(HttpStatus.BAD_REQUEST, "Profile image URL is invalid"); }
    }

    private String trimOrNull(String s, int maxLen) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : (t.length() <= maxLen ? t : t.substring(0, maxLen));
    }

    private String defaultIfBlank(String s, String fallback) { return (s == null || s.isBlank()) ? fallback : s.trim(); }
}

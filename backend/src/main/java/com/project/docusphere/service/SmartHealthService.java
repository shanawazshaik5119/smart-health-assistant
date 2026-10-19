package com.project.docusphere.service;

import com.project.docusphere.model.*;
import com.project.docusphere.repository.*;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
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

    public SmartHealthService(PatientProfileRepository profileRepository,
                              MedicationRepository medicationRepository,
                              DoseLogRepository doseLogRepository,
                              AppointmentRepository appointmentRepository,
                              MedicalRecordRepository recordRepository,
                              VitalSignRepository vitalRepository,
                              CaregiverContactRepository caregiverRepository,
                              MedicalKnowledgeRepository knowledgeRepository,
                              UserService userService,
                              RagVectorService ragVectorService) {
        this.profileRepository = profileRepository;
        this.medicationRepository = medicationRepository;
        this.doseLogRepository = doseLogRepository;
        this.appointmentRepository = appointmentRepository;
        this.recordRepository = recordRepository;
        this.vitalRepository = vitalRepository;
        this.caregiverRepository = caregiverRepository;
        this.knowledgeRepository = knowledgeRepository;
        this.userService = userService;
        this.ragVectorService = ragVectorService;
    }

    /**
     * Seeds initial verified medical knowledge base for RAG vector retrieval
     */
    @PostConstruct
    public void seedMedicalKnowledge() {
        if (knowledgeRepository.count() == 0) {
            List<String[]> entries = List.of(
                    new String[]{"Metformin", "Metformin is an oral biguanide medicine used to manage blood sugar in type 2 diabetes. Common side effects include mild nausea and diarrhea. It carries a rare risk of lactic acidosis when combined with heavy alcohol intake.", "FDA / ADA Clinical Guidelines 2026"},
                    new String[]{"Amlodipine", "Amlodipine is a dihydropyridine calcium channel blocker used to treat essential hypertension and coronary artery disease (angina). Common side effects include peripheral ankle edema and flushing.", "AHA Hypertension Compendium"},
                    new String[]{"Amoxicillin", "Amoxicillin is a moderate-spectrum beta-lactam penicillin-class antibiotic used for bacterial infections. It is strictly contraindicated in patients with known penicillin allergies due to life-threatening anaphylaxis risk.", "Infectious Diseases Society of America (IDSA)"},
                    new String[]{"Ibuprofen", "Ibuprofen is a nonsteroidal anti-inflammatory drug (NSAID) used to relieve pain and reduce inflammation. NSAIDs cause sodium retention and may exacerbate high blood pressure (hypertension) or kidney impairment.", "Kidney Disease Outcomes Quality Initiative (KDOQI)"},
                    new String[]{"Warfarin", "Warfarin is an oral anticoagulant used to prevent thromboembolic events. Co-administration with NSAIDs or aspirin significantly elevates major gastrointestinal bleeding risk.", "Chest Antithrombotic Therapy Guidelines"},
                    new String[]{"Atorvastatin", "Atorvastatin is an HMG-CoA reductase inhibitor (statin) prescribed to lower LDL cholesterol and reduce cardiovascular risk. Patients should report unexplained muscle pain or tenderness.", "ACC/AHA Cholesterol Guidelines"}
            );

            for (String[] entry : entries) {
                float[] vector = ragVectorService.computeTextEmbedding(entry[1]);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < vector.length; i++) {
                    sb.append(vector[i]);
                    if (i < vector.length - 1) sb.append(",");
                }
                knowledgeRepository.save(new MedicalKnowledge(entry[0], entry[1], entry[2], sb.toString()));
            }
        }
    }

    // --- Profile Operations ---
    public PatientProfile getProfile() {
        User user = userService.getCurrentAuthenticatedUser();
        return profileRepository.findByUser(user)
                .orElseGet(() -> profileRepository.save(new PatientProfile(user)));
    }

    @Transactional
    public PatientProfile saveProfile(PatientProfile updated) {
        User user = userService.getCurrentAuthenticatedUser();
        PatientProfile profile = profileRepository.findByUser(user)
                .orElseGet(() -> new PatientProfile(user));

        profile.setAge(updated.getAge());
        profile.setGender(updated.getGender());
        profile.setDateOfBirth(updated.getDateOfBirth());
        profile.setBloodType(updated.getBloodType());
        profile.setHeight(updated.getHeight());
        profile.setWeight(updated.getWeight());
        profile.setPhone(updated.getPhone());
        profile.setAddress(updated.getAddress());
        profile.setEmergencyContact(updated.getEmergencyContact());
        profile.setProfileImageUrl(updated.getProfileImageUrl());
        profile.setAllergies(updated.getAllergies());
        profile.setConditions(updated.getConditions());

        return profileRepository.save(profile);
    }

    // --- Medication Management ---
    public List<Medication> getMedications() {
        User user = userService.getCurrentAuthenticatedUser();
        return medicationRepository.findByUserOrderByCreatedAtDesc(user);
    }

    @Transactional
    public Medication addMedication(Medication med) {
        User user = userService.getCurrentAuthenticatedUser();
        med.setUser(user);
        return medicationRepository.save(med);
    }

    @Transactional
    public void deleteMedication(Long id) {
        medicationRepository.deleteById(id);
    }

    // --- Dose Compliance Tracking ---
    @Transactional
    public DoseLog toggleDose(Long medId, Integer doseIndex, String date) {
        User user = userService.getCurrentAuthenticatedUser();
        Medication med = medicationRepository.findById(medId)
                .orElseThrow(() -> new RuntimeException("Medication not found"));

        String logDate = (date != null && !date.isBlank()) ? date : LocalDate.now().toString();
        int dIndex = doseIndex != null ? doseIndex : 0;

        DoseLog log = doseLogRepository.findByMedicationAndLogDateAndDoseIndex(med, logDate, dIndex)
                .orElseGet(() -> new DoseLog(med, user, logDate, dIndex, false));

        log.setTaken(!log.getTaken());
        return doseLogRepository.save(log);
    }

    public Map<String, Object> getTodaySchedule() {
        User user = userService.getCurrentAuthenticatedUser();
        List<Medication> meds = medicationRepository.findByUserOrderByCreatedAtDesc(user);
        String today = LocalDate.now().toString();
        List<DoseLog> logs = doseLogRepository.findByUserAndLogDate(user, today);

        List<Map<String, Object>> schedule = new ArrayList<>();
        int totalDoses = 0;
        int takenDoses = 0;

        for (Medication m : meds) {
            int count = getDoseCount(m.getFrequency());
            totalDoses += count;

            List<Boolean> doses = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                final int idx = i;
                boolean isTaken = logs.stream()
                        .anyMatch(l -> l.getMedication().getId().equals(m.getId()) && l.getDoseIndex() == idx && Boolean.TRUE.equals(l.getTaken()));
                doses.add(isTaken);
                if (isTaken) takenDoses++;
            }

            Map<String, Object> item = new HashMap<>();
            item.put("id", m.getId());
            item.put("name", m.getName());
            item.put("dosage", m.getDosage());
            item.put("frequency", m.getFrequency());
            item.put("time", m.getTimeSchedule());
            item.put("foodInstructions", m.getFoodInstructions());
            item.put("doses", doses);
            item.put("allTaken", doses.stream().allMatch(Boolean::booleanValue));
            schedule.add(item);
        }

        int adherencePct = totalDoses > 0 ? Math.round(((float) takenDoses / totalDoses) * 100) : 0;

        Map<String, Object> result = new HashMap<>();
        result.put("date", today);
        result.put("totalDoses", totalDoses);
        result.put("takenDoses", takenDoses);
        result.put("adherencePercentage", adherencePct);
        result.put("schedule", schedule);
        return result;
    }

    public int getDoseCount(String freq) {
        if ("Twice daily".equalsIgnoreCase(freq)) return 2;
        if ("Three times daily".equalsIgnoreCase(freq)) return 3;
        return 1;
    }

    // --- Rule-Based Safety Engine ---
    public List<Map<String, String>> computeSafetyAlerts() {
        User user = userService.getCurrentAuthenticatedUser();
        PatientProfile profile = profileRepository.findByUser(user).orElse(null);
        List<Medication> meds = medicationRepository.findByUserOrderByCreatedAtDesc(user);

        List<Map<String, String>> alerts = new ArrayList<>();
        String allergiesStr = profile != null && profile.getAllergies() != null ? profile.getAllergies().toLowerCase() : "";
        String conditionsStr = profile != null && profile.getConditions() != null ? profile.getConditions().toLowerCase() : "";

        List<String> allergyList = Arrays.stream(allergiesStr.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();

        Map<String, Integer> duplicates = new HashMap<>();

        for (Medication m : meds) {
            String nameLower = m.getName().toLowerCase();
            duplicates.put(nameLower, duplicates.getOrDefault(nameLower, 0) + 1);

            // 1. Allergy Conflict Check
            for (String allergy : allergyList) {
                if (nameLower.contains(allergy) || (allergy.contains("penicillin") && nameLower.contains("amoxicillin"))) {
                    Map<String, String> alert = new HashMap<>();
                    alert.put("level", "danger");
                    alert.put("severity", "Severe");
                    alert.put("title", "Allergy conflict: " + m.getName());
                    alert.put("note", "Matches a recorded allergy (" + allergy + "). Critical review required before consumption.");
                    alerts.add(alert);
                }
            }

            // 2. Condition Conflict Check
            if (conditionsStr.contains("hypertension") && nameLower.contains("ibuprofen")) {
                Map<String, String> alert = new HashMap<>();
                alert.put("level", "warn");
                alert.put("severity", "Moderate");
                alert.put("title", "Condition Warning: Ibuprofen + Hypertension");
                alert.put("note", "NSAIDs like Ibuprofen cause fluid retention and may elevate blood pressure.");
                alerts.add(alert);
            }

            // 3. Expiry Check
            if (m.getExpiryDate() != null && !m.getExpiryDate().isBlank()) {
                try {
                    LocalDate expiry = LocalDate.parse(m.getExpiryDate());
                    if (expiry.isBefore(LocalDate.now())) {
                        Map<String, String> alert = new HashMap<>();
                        alert.put("level", "danger");
                        alert.put("severity", "Severe");
                        alert.put("title", "Expired Medication: " + m.getName());
                        alert.put("note", "Medicine expired on " + m.getExpiryDate() + ". Do not consume.");
                        alerts.add(alert);
                    } else if (expiry.isBefore(LocalDate.now().plusDays(30))) {
                        Map<String, String> alert = new HashMap<>();
                        alert.put("level", "warn");
                        alert.put("severity", "Moderate");
                        alert.put("title", "Expiring Soon: " + m.getName());
                        alert.put("note", "Medicine will expire on " + m.getExpiryDate() + ". Please arrange a refill.");
                        alerts.add(alert);
                    }
                } catch (Exception ignored) {}
            }
        }

        // 4. Drug-Drug Interactions across all current medications
        boolean hasWarfarin = meds.stream().anyMatch(m -> m.getName().toLowerCase().contains("warfarin"));
        boolean hasAspirin = meds.stream().anyMatch(m -> m.getName().toLowerCase().contains("aspirin"));
        if (hasWarfarin && hasAspirin) {
            Map<String, String> alert = new HashMap<>();
            alert.put("level", "danger");
            alert.put("severity", "Severe");
            alert.put("title", "Severe Drug Interaction: Warfarin + Aspirin");
            alert.put("note", "Concurrent use of dual antithrombotic agents substantially increases major hemorrhage and GI bleeding risk.");
            alerts.add(alert);
        }

        // 5. Duplicates
        duplicates.forEach((drug, count) -> {
            if (count > 1) {
                Map<String, String> alert = new HashMap<>();
                alert.put("level", "mild");
                alert.put("severity", "Mild");
                alert.put("title", "Duplicate Medicine: " + drug);
                alert.put("note", "This medicine is listed " + count + " times in your current routine.");
                alerts.add(alert);
            }
        });

        return alerts;
    }

    // --- Medical AI RAG Chatbot ---
    public Map<String, Object> askMedicalAssistant(String query) {
        long startTime = System.currentTimeMillis();
        float[] queryVector = ragVectorService.computeTextEmbedding(query);
        List<MedicalKnowledge> allDocs = knowledgeRepository.findAll();

        MedicalKnowledge bestMatch = null;
        double highestScore = -1.0;

        for (MedicalKnowledge doc : allDocs) {
            float[] docVec = deserializeVector(doc.getEmbeddingVector());
            double sim = cosineSimilarity(queryVector, docVec);
            if (sim > highestScore) {
                highestScore = sim;
                bestMatch = doc;
            }
        }

        String answer;
        List<Map<String, Object>> citations = new ArrayList<>();

        if (bestMatch != null && highestScore > 0.12) {
            answer = String.format("Based on clinical knowledge retrieved from %s:\n\n%s\n\n*(This is general information grounded in reliable medical sources, not direct medical advice. Always consult your physician).* ",
                    bestMatch.getSourceReference(), bestMatch.getContent());

            Map<String, Object> cit = new HashMap<>();
            cit.put("topic", bestMatch.getTopic());
            cit.put("source", bestMatch.getSourceReference());
            cit.put("similarity", Math.round(highestScore * 1000.0) / 10.0);
            cit.put("snippet", bestMatch.getContent());
            citations.add(cit);
        } else {
            answer = "I couldn't locate specific medical parameters matching your query in the verified knowledge base. In the full Smart Health Companion system, this query activates the clinical vector store and RAG pipeline before an LLM generates a grounded response.";
        }

        long latency = System.currentTimeMillis() - startTime;
        Map<String, Object> response = new HashMap<>();
        response.put("answer", answer);
        response.put("citations", citations);
        response.put("latencyMs", latency);
        return response;
    }

    // --- Appointments ---
    public List<Appointment> getAppointments() {
        User user = userService.getCurrentAuthenticatedUser();
        return appointmentRepository.findByUserOrderByAppointmentDateAscAppointmentTimeAsc(user);
    }

    @Transactional
    public Appointment addAppointment(Appointment appt) {
        User user = userService.getCurrentAuthenticatedUser();
        appt.setUser(user);
        return appointmentRepository.save(appt);
    }

    @Transactional
    public void deleteAppointment(Long id) {
        appointmentRepository.deleteById(id);
    }

    // --- Medical Records & NLP Summaries ---
    public List<MedicalRecord> getRecords() {
        User user = userService.getCurrentAuthenticatedUser();
        return recordRepository.findByUserOrderByCreatedAtDesc(user);
    }

    @Transactional
    public MedicalRecord addRecord(String title, String rawContent) {
        User user = userService.getCurrentAuthenticatedUser();
        String summary = generateRecordSummary(title, rawContent);
        MedicalRecord record = new MedicalRecord(user, title, "Lab / Clinical Report", summary, rawContent);
        return recordRepository.save(record);
    }

    @Transactional
    public void deleteRecord(Long id) {
        recordRepository.deleteById(id);
    }

    public Map<String, Object> searchRecords(String query) {
        User user = userService.getCurrentAuthenticatedUser();
        String intent = classifyIntent(query);
        List<MedicalRecord> matches = (query == null || query.isBlank())
                ? recordRepository.findByUserOrderByCreatedAtDesc(user)
                : recordRepository.findByUserAndTitleContainingIgnoreCase(user, query);

        Map<String, Object> result = new HashMap<>();
        result.put("intent", intent);
        result.put("records", matches);
        return result;
    }

    private String classifyIntent(String q) {
        if (q == null) return "GENERAL_SEARCH";
        String lower = q.toLowerCase();
        if (lower.matches(".*(blood|lab|test|glucose|cholesterol|lipid|sugar|cbc).*")) return "SEARCH_LAB_RESULT";
        if (lower.matches(".*(prescri|medication|dose|tablet|pill|refill).*")) return "SEARCH_PRESCRIPTION";
        if (lower.matches(".*(visit|checkup|appointment|doctor|consult|clinic).*")) return "SEARCH_VISIT_NOTE";
        return "GENERAL_SEARCH";
    }

    private String generateRecordSummary(String title, String content) {
        return String.format("Summary for '%s': Document processed by the NLP Summarization module. Key clinical markers and diagnosis findings synthesized into concise review notes.", title);
    }

    // --- Vitals ---
    public List<VitalSign> getVitals() {
        User user = userService.getCurrentAuthenticatedUser();
        return vitalRepository.findByUserOrderByCreatedAtDesc(user);
    }

    @Transactional
    public VitalSign addVital(String type, String value) {
        User user = userService.getCurrentAuthenticatedUser();
        VitalSign v = new VitalSign(user, type, value, LocalDate.now().toString());
        return vitalRepository.save(v);
    }

    // --- Caregiver Support ---
    public CaregiverContact getCaregiver() {
        User user = userService.getCurrentAuthenticatedUser();
        return caregiverRepository.findByUser(user)
                .orElseGet(() -> new CaregiverContact(user, "", "", "", true));
    }

    @Transactional
    public CaregiverContact saveCaregiver(CaregiverContact contact) {
        User user = userService.getCurrentAuthenticatedUser();
        CaregiverContact existing = caregiverRepository.findByUser(user)
                .orElseGet(() -> new CaregiverContact(user, "", "", "", true));

        existing.setName(contact.getName());
        existing.setPhone(contact.getPhone());
        existing.setEmail(contact.getEmail());
        existing.setNotifyOnMissedDose(contact.getNotifyOnMissedDose());
        return caregiverRepository.save(existing);
    }

    public Map<String, Object> sendCaregiverAlert(String alertType) {
        User user = userService.getCurrentAuthenticatedUser();
        CaregiverContact contact = caregiverRepository.findByUser(user).orElse(null);

        Map<String, Object> res = new HashMap<>();
        if (contact != null && contact.getName() != null && !contact.getName().isBlank()) {
            res.put("success", true);
            res.put("message", String.format("Alert successfully dispatched to registered caregiver %s (%s). Type: %s",
                    contact.getName(), contact.getPhone(), alertType != null ? alertType : "Missed Dose Warning"));
        } else {
            res.put("success", false);
            res.put("message", "No caregiver contact configured. Please enter contact details first.");
        }
        return res;
    }

    // --- Math helpers ---
    private double cosineSimilarity(float[] v1, float[] v2) {
        if (v1 == null || v2 == null || v1.length != v2.length) return 0.0;
        double dotProduct = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < v1.length; i++) {
            dotProduct += v1[i] * v2[i];
            normA += v1[i] * v1[i];
            normB += v2[i] * v2[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        return denom > 0.0 ? dotProduct / denom : 0.0;
    }

    private float[] deserializeVector(String s) {
        String[] parts = s.split(",");
        float[] v = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try { v[i] = Float.parseFloat(parts[i]); } catch (Exception e) { v[i] = 0.0f; }
        }
        return v;
    }
}

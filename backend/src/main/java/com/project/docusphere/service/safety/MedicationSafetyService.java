package com.project.docusphere.service.safety;

import com.project.docusphere.model.Medication;
import com.project.docusphere.model.PatientProfile;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class MedicationSafetyService {

    public static final String DISCLAIMER =
            "Advisory only: this checker evaluates a limited set of built-in rules and is not a comprehensive " +
            "drug-interaction database. Absence of an alert does not prove a medication is safe. Do not stop or " +
            "change prescribed medications without consulting your prescriber or pharmacist.";

    private static final Set<String> VALID_FREQUENCIES = Set.of("once daily", "twice daily", "three times daily", "as needed");
    private static final Map<String, List<String>> ALLERGY_CROSS_REACTIVITY = Map.of(
            "penicillin", List.of("amoxicillin", "ampicillin", "piperacillin", "amoxicillin-clavulanate", "penicillin"),
            "sulfa", List.of("sulfamethoxazole", "trimethoprim-sulfamethoxazole", "bactrim", "sulfasalazine", "sulfa"),
            "sulfonamide", List.of("sulfamethoxazole", "trimethoprim-sulfamethoxazole", "sulfasalazine", "sulfonamide"),
            "nsaid", List.of("ibuprofen", "naproxen", "diclofenac", "ketorolac", "aspirin")
    );

    private record InteractionRule(String ruleId, String drugA, String drugB, String level, String severity,
                                   String title, String note, String source, String recommendation) {}
    private record ConditionRule(String ruleId, String conditionKeyword, String drugKeyword, String level, String severity,
                                 String title, String note, String source, String recommendation) {}

    private static final List<InteractionRule> INTERACTION_RULES = List.of(
            new InteractionRule("DDI-001", "warfarin", "aspirin", "danger", "Severe",
                    "Potential Interaction: Warfarin + Aspirin",
                    "Concurrent anticoagulant and antiplatelet therapy increases major bleeding and GI hemorrhage risk.",
                    "CHEST Antithrombotic Therapy Guidelines (educational subset)",
                    "Confirm with your prescriber or pharmacist before combining these medicines; do not stop prescribed warfarin abruptly."),
            new InteractionRule("DDI-002", "warfarin", "ibuprofen", "danger", "Severe",
                    "Potential Interaction: Warfarin + Ibuprofen (NSAID)",
                    "NSAIDs combined with warfarin substantially increase risk of gastrointestinal and systemic bleeding.",
                    "FDA Drug Labeling / Anticoagulation Safety Guidance (educational subset)",
                    "Ask a pharmacist or physician about safer pain-relief alternatives before taking ibuprofen with warfarin."),
            new InteractionRule("DDI-003", "warfarin", "naproxen", "danger", "Severe",
                    "Potential Interaction: Warfarin + Naproxen (NSAID)",
                    "NSAIDs combined with warfarin substantially increase risk of gastrointestinal and systemic bleeding.",
                    "FDA Drug Labeling / Anticoagulation Safety Guidance (educational subset)",
                    "Ask a pharmacist or physician about safer pain-relief alternatives before taking naproxen with warfarin."),
            new InteractionRule("DDI-004", "aspirin", "ibuprofen", "warn", "Moderate",
                    "Potential Interaction: Aspirin + Ibuprofen",
                    "Ibuprofen may reduce the antiplatelet effect of low-dose aspirin and increase GI irritation/bleeding risk.",
                    "FDA Information on Ibuprofen and Aspirin Timing (educational subset)",
                    "Consult your pharmacist about timing or alternative pain relief.")
    );

    private static final List<ConditionRule> CONDITION_RULES = List.of(
            new ConditionRule("COND-001", "hypertension", "ibuprofen", "warn", "Moderate",
                    "Condition Precaution: Ibuprofen + Hypertension",
                    "NSAIDs such as ibuprofen may promote sodium/fluid retention and raise blood pressure.",
                    "AHA/ACC Hypertension Guideline Precautions (educational subset)",
                    "Discuss pain-relief options with your prescriber or pharmacist, especially if blood pressure is elevated."),
            new ConditionRule("COND-002", "hypertension", "naproxen", "warn", "Moderate",
                    "Condition Precaution: Naproxen + Hypertension",
                    "NSAIDs such as naproxen may promote sodium/fluid retention and raise blood pressure.",
                    "AHA/ACC Hypertension Guideline Precautions (educational subset)",
                    "Discuss pain-relief options with your prescriber or pharmacist."),
            new ConditionRule("COND-003", "kidney", "ibuprofen", "warn", "Moderate",
                    "Condition Precaution: Ibuprofen + Kidney Condition",
                    "NSAIDs can reduce renal blood flow and may worsen kidney function.",
                    "KDOQI / NSAID Renal Precaution Guidance (educational subset)",
                    "Consult your clinician before using NSAIDs if you have kidney disease."),
            new ConditionRule("COND-004", "renal", "ibuprofen", "warn", "Moderate",
                    "Condition Precaution: Ibuprofen + Renal Condition",
                    "NSAIDs can reduce renal blood flow and may worsen kidney function.",
                    "KDOQI / NSAID Renal Precaution Guidance (educational subset)",
                    "Consult your clinician before using NSAIDs if you have reduced kidney function."),
            new ConditionRule("COND-005", "asthma", "aspirin", "warn", "Moderate",
                    "Condition Precaution: Aspirin + Asthma",
                    "Some people with asthma experience aspirin-exacerbated respiratory symptoms.",
                    "GINA / Aspirin-Exacerbated Respiratory Disease Precaution (educational subset)",
                    "Verify with your doctor or pharmacist before taking aspirin if you have asthma.")
    );

    public List<Map<String, String>> evaluateAlerts(PatientProfile profile, List<Medication> medications) {
        return evaluateAlerts(profile, medications, LocalDate.now(Clock.systemUTC()));
    }

    public List<Map<String, String>> evaluateAlerts(PatientProfile profile, List<Medication> medications, LocalDate today) {
        if (medications == null || medications.isEmpty()) return List.of();
        List<Map<String, String>> alerts = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        List<String> allergies = splitCsvNormalized(profile != null ? profile.getAllergies() : null);
        List<String> conditions = splitCsvNormalized(profile != null ? profile.getConditions() : null);
        Map<String, List<Medication>> byNormalizedName = new LinkedHashMap<>();

        for (Medication m : medications) {
            String rawName = m.getName() == null ? "" : m.getName().trim();
            String nameLower = normalizeText(rawName);
            if (nameLower.isBlank()) {
                addUnique(alerts, seenKeys, "DQ-001-" + m.getId(), alert("DQ-001", "DATA_QUALITY", "warn", "Moderate",
                        "Incomplete Medication Record: Missing Name", "A medication entry has a blank name and cannot be checked accurately.",
                        "Record Validation Rule", "Update or remove this medication record so safety checks can run properly.", "Medication ID " + m.getId()));
                continue;
            }
            byNormalizedName.computeIfAbsent(nameLower, k -> new ArrayList<>()).add(m);

            if (m.getDosage() == null || m.getDosage().isBlank()) {
                addUnique(alerts, seenKeys, "DQ-002-" + nameLower, alert("DQ-002", "DATA_QUALITY", "mild", "Low",
                        "Incomplete Information: Missing Dosage (" + rawName + ")", "No dosage strength is recorded for this medication.",
                        "Record Validation Rule", "Enter the exact dosage from your prescription label or ask your pharmacist.", rawName));
            }
            String freqLower = normalizeText(m.getFrequency());
            if (freqLower.isBlank() || !VALID_FREQUENCIES.contains(freqLower)) {
                addUnique(alerts, seenKeys, "DQ-003-" + nameLower, alert("DQ-003", "DATA_QUALITY", "mild", "Low",
                        "Incomplete Schedule: " + rawName, "Frequency '" + (m.getFrequency() == null ? "" : m.getFrequency()) + "' is not a standard schedule.",
                        "Schedule Validation Rule", "Choose Once daily, Twice daily, Three times daily, or As needed so reminders calculate accurately.", rawName));
            }
            if (!"as needed".equals(freqLower)) {
                String timeStr = m.getTimeSchedule() == null ? "" : m.getTimeSchedule().trim();
                if (!isValidTime(timeStr)) {
                    addUnique(alerts, seenKeys, "DQ-004-" + nameLower, alert("DQ-004", "DATA_QUALITY", "mild", "Low",
                            "Invalid Reminder Time: " + rawName, "Scheduled time '" + timeStr + "' is not a valid HH:mm value.",
                            "Schedule Validation Rule", "Set a valid 24-hour time (e.g. 08:00) for accurate reminders.", rawName));
                }
            }

            for (String allergy : allergies) {
                if (allergy.length() < 3) continue;
                boolean directMatch = containsWordOrPhrase(nameLower, allergy);
                boolean classMatch = false;
                for (Map.Entry<String, List<String>> entry : ALLERGY_CROSS_REACTIVITY.entrySet()) {
                    if (containsWordOrPhrase(allergy, entry.getKey())) {
                        for (String member : entry.getValue()) {
                            if (containsWordOrPhrase(nameLower, member)) { classMatch = true; break; }
                        }
                    }
                }
                if (directMatch || classMatch) {
                    String reason = directMatch
                            ? "Matches your recorded allergy '" + allergy + "'."
                            : "Belongs to a class associated with your recorded allergy '" + allergy + "'.";
                    addUnique(alerts, seenKeys, "ALLERGY-" + nameLower + "-" + allergy, alert("ALLERGY-001", "ALLERGY", "danger", "Severe",
                            "Allergy Conflict: " + rawName, reason,
                            "Patient Profile Allergy Cross-Check (penicillin/sulfa/NSAID subset)",
                            "Do not take until verified by your prescribing clinician or pharmacist.", rawName + " + allergy:" + allergy));
                }
            }

            for (ConditionRule cr : CONDITION_RULES) {
                if (conditions.stream().anyMatch(c -> containsWordOrPhrase(c, cr.conditionKeyword()))
                        && containsWordOrPhrase(nameLower, cr.drugKeyword())) {
                    addUnique(alerts, seenKeys, cr.ruleId() + "-" + nameLower, alert(cr.ruleId(), "CONDITION", cr.level(), cr.severity(),
                            cr.title(), cr.note(), cr.source(), cr.recommendation(), rawName + " + condition:" + cr.conditionKeyword()));
                }
            }

            if (m.getExpiryDate() != null && !m.getExpiryDate().isBlank()) {
                try {
                    LocalDate expiry = LocalDate.parse(m.getExpiryDate().trim());
                    if (expiry.isBefore(today)) {
                        addUnique(alerts, seenKeys, "EXP-001-" + m.getId(), alert("EXP-001", "EXPIRY", "danger", "Severe",
                                "Expired Medication: " + rawName, "Recorded expiry date (" + expiry + ") has passed.",
                                "Medication Storage & Expiry Guidance",
                                "Avoid taking expired medicine; consult a pharmacist about safe disposal and a fresh refill.", rawName + " (" + expiry + ")"));
                    } else if (!expiry.isAfter(today.plusDays(30))) {
                        addUnique(alerts, seenKeys, "EXP-002-" + m.getId(), alert("EXP-002", "EXPIRY", "warn", "Moderate",
                                "Expiring Soon: " + rawName, "Recorded expiry date (" + expiry + ") is within 30 days.",
                                "Medication Storage & Expiry Guidance", "Plan a refill with your pharmacy before the expiry date.", rawName + " (" + expiry + ")"));
                    }
                } catch (DateTimeParseException ex) {
                    addUnique(alerts, seenKeys, "EXP-003-" + m.getId(), alert("EXP-003", "DATA_QUALITY", "mild", "Low",
                            "Invalid Expiry Date: " + rawName, "Expiry date '" + m.getExpiryDate() + "' could not be parsed (expected YYYY-MM-DD).",
                            "Record Validation Rule", "Re-enter the expiry date printed on the package in YYYY-MM-DD format.", rawName));
                }
            }
        }

        List<String> allMedNames = new ArrayList<>(byNormalizedName.keySet());
        for (InteractionRule rule : INTERACTION_RULES) {
            if (allMedNames.stream().anyMatch(n -> containsWordOrPhrase(n, rule.drugA()))
                    && allMedNames.stream().anyMatch(n -> containsWordOrPhrase(n, rule.drugB()))) {
                addUnique(alerts, seenKeys, rule.ruleId(), alert(rule.ruleId(), "INTERACTION", rule.level(), rule.severity(),
                        rule.title(), rule.note(), rule.source(), rule.recommendation(), rule.drugA() + " + " + rule.drugB()));
            }
        }

        for (Map.Entry<String, List<Medication>> entry : byNormalizedName.entrySet()) {
            List<Medication> group = entry.getValue();
            if (group.size() > 1) {
                String displayName = group.get(0).getName().trim();
                Set<String> distinctDosages = new HashSet<>(), distinctFreqs = new HashSet<>();
                for (Medication g : group) {
                    distinctDosages.add(normalizeText(g.getDosage()));
                    distinctFreqs.add(normalizeText(g.getFrequency()));
                }
                if (distinctDosages.size() > 1 || distinctFreqs.size() > 1) {
                    addUnique(alerts, seenKeys, "DUP-002-" + entry.getKey(), alert("DUP-002", "DUPLICATE", "warn", "Moderate",
                            "Conflicting Duplicate Entries: " + displayName, "Listed " + group.size() + " times with different dosages or schedules.",
                            "Duplicate Therapy & Schedule Check",
                            "Confirm the single active dose and schedule with your prescriber or pharmacist to avoid double-dosing.", displayName + " (" + group.size() + " entries)"));
                } else {
                    addUnique(alerts, seenKeys, "DUP-001-" + entry.getKey(), alert("DUP-001", "DUPLICATE", "mild", "Low",
                            "Duplicate Medicine: " + displayName, "Listed " + group.size() + " times in your current routine.",
                            "Duplicate Therapy Check", "Verify whether duplicate entries are intentional or remove the extra record.", displayName + " (" + group.size() + " entries)"));
                }
            }
        }
        return alerts;
    }

    public Map<String, Object> buildSafetyReport(PatientProfile profile, List<Medication> medications) {
        List<Map<String, String>> alerts = evaluateAlerts(profile, medications);
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("alerts", alerts);
        report.put("alertCount", alerts.size());
        report.put("disclaimer", DISCLAIMER);
        report.put("knowledgeSource", "Built-in advisory rule set (limited educational subset — no external drug database configured)");
        report.put("medicationsChecked", medications != null ? medications.size() : 0);
        return report;
    }

    private Map<String, String> alert(String ruleId, String category, String level, String severity, String title,
                                      String note, String source, String recommendation, String triggeredBy) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("ruleId", ruleId); m.put("category", category); m.put("level", level); m.put("severity", severity);
        m.put("title", title); m.put("note", note); m.put("source", source);
        m.put("recommendation", recommendation); m.put("triggeredBy", triggeredBy);
        return m;
    }

    private void addUnique(List<Map<String, String>> list, Set<String> seen, String key, Map<String, String> alert) {
        if (seen.add(key)) list.add(alert);
    }

    private List<String> splitCsvNormalized(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split("[,;]")).map(this::normalizeText).filter(s -> !s.isBlank()).distinct().toList();
    }

    private String normalizeText(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private boolean containsWordOrPhrase(String haystack, String needle) {
        if (haystack == null || needle == null || haystack.isBlank() || needle.isBlank()) return false;
        return Pattern.compile("(?i)(^|[^a-z0-9])" + Pattern.quote(needle) + "([^a-z0-9]|$)").matcher(haystack).find();
    }

    private boolean isValidTime(String t) {
        if (t == null || t.isBlank()) return false;
        try { LocalTime.parse(t); return true; }
        catch (DateTimeParseException e) { return false; }
    }
}
